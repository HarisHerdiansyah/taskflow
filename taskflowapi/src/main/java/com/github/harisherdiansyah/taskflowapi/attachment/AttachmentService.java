package com.github.harisherdiansyah.taskflowapi.attachment;

import com.github.harisherdiansyah.taskflowapi.attachment.dto.CreateAttachmentUploadUrlRequest;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.UploadUrlResponse;
import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import com.github.harisherdiansyah.taskflowapi.common.exception.StorageUnavailableException;
import com.github.harisherdiansyah.taskflowapi.project.Project;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMember;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMemberRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRole;
import com.github.harisherdiansyah.taskflowapi.ticket.Ticket;
import com.github.harisherdiansyah.taskflowapi.ticket.TicketRepository;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class AttachmentService {

  private final ProjectRepository projectRepository;
  private final ProjectMemberRepository projectMemberRepository;
  private final TicketRepository ticketRepository;
  private final StringRedisTemplate redisTemplate;
  private final ObjectProvider<S3Presigner> presignerProvider;
  private final ObjectMapper objectMapper;

  @Value("${app.storage.r2.bucket:}")
  private String bucket;

  @Transactional(readOnly = true)
  public UploadUrlResponse createUploadUrl(
    UUID userId,
    CreateAttachmentUploadUrlRequest request
  ) {
    validateRequest(request);

    Project project = projectRepository
      .findByCodePrefix(request.codePrefix())
      .orElseThrow(() ->
        new DataNotFoundException(
          String.format("Project (%s) not found.", request.codePrefix())
        )
      );

    if (project.isArchived()) {
      throw new ForbiddenException(
        String.format(
          "Project (%s) is archived and cannot be modified.",
          project.getCodePrefix()
        )
      );
    }

    ProjectMember caller = projectMemberRepository
      .findByProjectIdAndUserId(project.getId(), userId)
      .orElseThrow(() ->
        new ForbiddenException("You're not a member of this project.")
      );

    Ticket ticket = ticketRepository
      .findById(request.ticketId())
      .orElseThrow(() ->
        new DataNotFoundException("Ticket not found or access denied.")
      );

    if (!ticket.getProject().getId().equals(project.getId())) {
      throw new DataNotFoundException("Ticket not found or access denied.");
    }

    if (
      !ticket.isVisibleToMember() && caller.getRole() == ProjectRole.member
    ) {
      throw new ForbiddenException(
        "You're not allowed to attach files to this ticket."
      );
    }

    S3Presigner presigner = requirePresigner();
    String configuredBucket = requireBucket();
    String mimeType = request.mimeType().trim();
    String title = request.title().trim();
    String objectKey = "tmp/" + UUID.randomUUID();
    OffsetDateTime expiresAt = OffsetDateTime.now(ZoneOffset.UTC).plus(
      AttachmentUploadPolicy.UPLOAD_INTENT_TTL
    );

    PutObjectRequest putObjectRequest = PutObjectRequest.builder()
      .bucket(configuredBucket)
      .key(objectKey)
      .contentType(mimeType)
      .contentLength(request.sizeBytes())
      .build();

    var presignedRequest = PutObjectPresignRequest.builder()
      .signatureDuration(AttachmentUploadPolicy.UPLOAD_INTENT_TTL)
      .putObjectRequest(putObjectRequest)
      .build();

    String uploadUrl;
    try {
      uploadUrl = presigner
        .presignPutObject(presignedRequest)
        .url()
        .toString();
    } catch (SdkClientException exception) {
      throw new StorageUnavailableException(
        "Could not create an upload URL.",
        exception
      );
    }

    AttachmentUploadIntent intent = new AttachmentUploadIntent(
      userId,
      project.getId(),
      project.getCodePrefix(),
      ticket.getId(),
      request.attachmentScope(),
      request.category(),
      title,
      mimeType,
      request.sizeBytes()
    );

    String redisValue;
    try {
      redisValue = objectMapper.writeValueAsString(intent);
    } catch (JacksonException exception) {
      throw new IllegalStateException(
        "Could not serialize the attachment upload intent.",
        exception
      );
    }

    redisTemplate
      .opsForValue()
      .set(
        AttachmentUploadIntent.redisKey(objectKey),
        redisValue,
        AttachmentUploadPolicy.UPLOAD_INTENT_TTL
      );

    return new UploadUrlResponse(
      uploadUrl,
      objectKey,
      expiresAt,
      Map.of("Content-Type", mimeType)
    );
  }

  private void validateRequest(CreateAttachmentUploadUrlRequest request) {
    if (request.attachmentScope() != AttachmentScope.ticket) {
      throw new BadRequestException(
        "Only ticket-scoped attachments are currently supported."
      );
    }

    if (request.category() == AttachmentCategory.link) {
      throw new BadRequestException(
        "Link attachments must use the link endpoint."
      );
    }

    if (request.sizeBytes() > AttachmentUploadPolicy.MAX_UPLOAD_SIZE_BYTES) {
      throw new BadRequestException("File size must not exceed 5 MB.");
    }
  }

  private S3Presigner requirePresigner() {
    S3Presigner presigner = presignerProvider.getIfAvailable();
    if (presigner == null) {
      throw new StorageUnavailableException(
        "Object storage is disabled or not configured."
      );
    }
    return presigner;
  }

  private String requireBucket() {
    if (!StringUtils.hasText(bucket)) {
      throw new StorageUnavailableException(
        "Object storage bucket is not configured."
      );
    }
    return bucket;
  }
}
