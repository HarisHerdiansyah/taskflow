package com.github.harisherdiansyah.taskflowapi.attachment;

import com.github.harisherdiansyah.taskflowapi.attachment.dto.AttachmentResponse;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.CreateAttachmentLinkRequest;
import com.github.harisherdiansyah.taskflowapi.common.exception.ConflictException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import com.github.harisherdiansyah.taskflowapi.project.Project;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMember;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMemberRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRole;
import com.github.harisherdiansyah.taskflowapi.ticket.Ticket;
import com.github.harisherdiansyah.taskflowapi.ticket.TicketRepository;
import com.github.harisherdiansyah.taskflowapi.user.User;
import com.github.harisherdiansyah.taskflowapi.user.UserRepository;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AttachmentPersistenceService {

  private final AttachmentRepository attachmentRepository;
  private final ProjectRepository projectRepository;
  private final ProjectMemberRepository projectMemberRepository;
  private final TicketRepository ticketRepository;
  private final UserRepository userRepository;

  @Transactional(readOnly = true)
  public AuthorizedTarget authorizeTicketTarget(
    String codePrefix,
    UUID ticketId,
    UUID userId
  ) {
    Project project = projectRepository
      .findByCodePrefix(codePrefix)
      .orElseThrow(() ->
        new DataNotFoundException(
          String.format("Project (%s) not found.", codePrefix)
        )
      );
    UploadTarget target = requireAuthorizedTarget(
      project,
      ticketId,
      userId
    );
    return new AuthorizedTarget(
      project.getId(),
      project.getCodePrefix(),
      target.ticket().getId()
    );
  }

  @Transactional(readOnly = true)
  public Optional<AttachmentResponse> findByObjectKeyForUser(
    String objectKey,
    UUID userId
  ) {
    return attachmentRepository
      .findByObjectKey(objectKey)
      .map(attachment -> {
        if (
          attachment.getScope() != AttachmentScope.ticket ||
          attachment.getTicket() == null
        ) {
          throw new ConflictException(
            "Stored object key is not associated with a ticket attachment."
          );
        }
        requireAuthorizedTarget(
          attachment.getProject(),
          attachment.getTicket().getId(),
          userId
        );
        return toResponse(attachment);
      });
  }

  @Transactional(readOnly = true)
  public void authorizeUploadIntent(
    UUID userId,
    AttachmentUploadIntent intent
  ) {
    requireAuthorizedIntent(userId, intent);
  }

  @Transactional
  public AttachmentResponse createConfirmedAttachment(
    UUID userId,
    AttachmentUploadIntent intent,
    String finalObjectKey
  ) {
    UploadTarget target = requireAuthorizedIntent(userId, intent);
    User uploader = userRepository
      .findById(userId)
      .orElseThrow(() -> new DataNotFoundException("User not found."));

    Attachment attachment = Attachment.builder()
      .project(target.project())
      .ticket(target.ticket())
      .uploadedBy(uploader)
      .scope(intent.attachmentScope())
      .category(intent.category())
      .title(intent.title())
      .objectKey(finalObjectKey)
      .mimeType(intent.mimeType())
      .sizeBytes(intent.sizeBytes())
      .build();

    return toResponse(
      attachmentRepository.saveAndFlush(attachment)
    );
  }

  @Transactional
  public AttachmentResponse createLinkAttachment(
    UUID userId,
    CreateAttachmentLinkRequest request
  ) {
    Project project = projectRepository
      .findByCodePrefix(request.codePrefix())
      .orElseThrow(() ->
        new DataNotFoundException(
          String.format("Project (%s) not found.", request.codePrefix())
        )
      );
    UploadTarget target = requireAuthorizedTarget(
      project,
      request.ticketId(),
      userId
    );
    User uploader = userRepository
      .findById(userId)
      .orElseThrow(() -> new DataNotFoundException("User not found."));

    Attachment attachment = Attachment.builder()
      .project(target.project())
      .ticket(target.ticket())
      .uploadedBy(uploader)
      .scope(request.attachmentScope())
      .category(AttachmentCategory.link)
      .title(request.title().trim())
      .externalUrl(request.externalUrl().trim())
      .build();

    return toResponse(attachmentRepository.saveAndFlush(attachment));
  }

  private UploadTarget requireAuthorizedTarget(
    Project project,
    UUID ticketId,
    UUID userId
  ) {
    UUID projectId = project.getId();
    if (project.isArchived()) {
      throw new ForbiddenException(
        String.format(
          "Project (%s) is archived and cannot be modified.",
          project.getCodePrefix()
        )
      );
    }

    ProjectMember caller = projectMemberRepository
      .findByProjectIdAndUserId(projectId, userId)
      .orElseThrow(() ->
        new ForbiddenException("You're not a member of this project.")
      );

    Ticket ticket = ticketRepository
      .findById(ticketId)
      .orElseThrow(() ->
        new DataNotFoundException("Ticket not found or access denied.")
      );

    if (!ticket.getProject().getId().equals(projectId)) {
      throw new DataNotFoundException("Ticket not found or access denied.");
    }

    if (
      !ticket.isVisibleToMember() && caller.getRole() == ProjectRole.member
    ) {
      throw new ForbiddenException(
        "You're not allowed to attach files to this ticket."
      );
    }

    return new UploadTarget(project, ticket);
  }

  private UploadTarget requireAuthorizedIntent(
    UUID userId,
    AttachmentUploadIntent intent
  ) {
    Project project = projectRepository
      .findById(intent.projectId())
      .orElseThrow(() -> new DataNotFoundException("Project not found."));
    UploadTarget target = requireAuthorizedTarget(
      project,
      intent.ticketId(),
      userId
    );
    if (!target.project().getCodePrefix().equals(intent.codePrefix())) {
      throw new ConflictException("Upload intent is invalid.");
    }
    return target;
  }

  private AttachmentResponse toResponse(Attachment attachment) {
    return new AttachmentResponse(
      attachment.getId(),
      attachment.getProject().getId(),
      attachment.getTicket().getId(),
      attachment.getScope(),
      attachment.getCategory(),
      attachment.getTitle(),
      attachment.getObjectKey(),
      attachment.getExternalUrl(),
      attachment.getMimeType(),
      attachment.getSizeBytes(),
      attachment.getCreatedAt()
    );
  }

  private record UploadTarget(Project project, Ticket ticket) {}

  record AuthorizedTarget(UUID projectId, String codePrefix, UUID ticketId) {}
}
