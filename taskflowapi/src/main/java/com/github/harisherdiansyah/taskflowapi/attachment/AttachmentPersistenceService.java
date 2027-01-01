package com.github.harisherdiansyah.taskflowapi.attachment;

import com.github.harisherdiansyah.taskflowapi.attachment.dto.AttachmentResponse;
import com.github.harisherdiansyah.taskflowapi.common.exception.ConflictException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import com.github.harisherdiansyah.taskflowapi.project.Project;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMember;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMemberRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRole;
import com.github.harisherdiansyah.taskflowapi.project.Sprint;
import com.github.harisherdiansyah.taskflowapi.project.SprintRepository;
import com.github.harisherdiansyah.taskflowapi.ticket.Ticket;
import com.github.harisherdiansyah.taskflowapi.ticket.TicketRepository;
import com.github.harisherdiansyah.taskflowapi.user.User;
import com.github.harisherdiansyah.taskflowapi.user.UserRepository;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Isolates database reads and short transactions for attachment authorization
 * and persistence so DB connections are never held during S3/R2 network calls.
 */
@Service
@RequiredArgsConstructor
public class AttachmentPersistenceService {

  private final AttachmentRepository attachmentRepository;
  private final ProjectRepository projectRepository;
  private final ProjectMemberRepository projectMemberRepository;
  private final SprintRepository sprintRepository;
  private final TicketRepository ticketRepository;
  private final UserRepository userRepository;

  @Transactional(readOnly = true)
  public AuthorizedTarget authorizeTarget(
    String codePrefix,
    AttachmentScope scope,
    UUID sprintId,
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
    ResolvedTarget target = requireAuthorizedTarget(
      project,
      scope,
      sprintId,
      ticketId,
      userId
    );
    return new AuthorizedTarget(
      target.project().getId(),
      target.project().getCodePrefix(),
      target.sprint() != null ? target.sprint().getId() : null,
      target.ticket() != null ? target.ticket().getId() : null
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
        UUID sprintId = attachment.getSprint() != null
          ? attachment.getSprint().getId()
          : null;
        UUID ticketId = attachment.getTicket() != null
          ? attachment.getTicket().getId()
          : null;
        requireAuthorizedTarget(
          attachment.getProject(),
          attachment.getScope(),
          sprintId,
          ticketId,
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
    ResolvedTarget target = requireAuthorizedIntent(userId, intent);
    User uploader = userRepository
      .findById(userId)
      .orElseThrow(() -> new DataNotFoundException("User not found."));

    Attachment attachment = Attachment.builder()
      .project(target.project())
      .sprint(target.sprint())
      .ticket(target.ticket())
      .uploadedBy(uploader)
      .scope(intent.attachmentScope())
      .category(intent.category())
      .title(intent.title())
      .objectKey(finalObjectKey)
      .mimeType(intent.mimeType())
      .sizeBytes(intent.sizeBytes())
      .build();

    return toResponse(attachmentRepository.saveAndFlush(attachment));
  }

  @Transactional
  public AttachmentResponse createLinkAttachment(
    UUID userId,
    String codePrefix,
    AttachmentScope scope,
    UUID sprintId,
    UUID ticketId,
    String title,
    String externalUrl
  ) {
    Project project = projectRepository
      .findByCodePrefix(codePrefix)
      .orElseThrow(() ->
        new DataNotFoundException(
          String.format("Project (%s) not found.", codePrefix)
        )
      );
    ResolvedTarget target = requireAuthorizedTarget(
      project,
      scope,
      sprintId,
      ticketId,
      userId
    );
    User uploader = userRepository
      .findById(userId)
      .orElseThrow(() -> new DataNotFoundException("User not found."));

    Attachment attachment = Attachment.builder()
      .project(target.project())
      .sprint(target.sprint())
      .ticket(target.ticket())
      .uploadedBy(uploader)
      .scope(scope)
      .category(AttachmentCategory.link)
      .title(title)
      .externalUrl(externalUrl)
      .build();

    return toResponse(attachmentRepository.saveAndFlush(attachment));
  }

  private ResolvedTarget requireAuthorizedIntent(
    UUID userId,
    AttachmentUploadIntent intent
  ) {
    Project project = projectRepository
      .findById(intent.projectId())
      .orElseThrow(() -> new DataNotFoundException("Project not found."));
    if (!project.getCodePrefix().equals(intent.codePrefix())) {
      throw new ConflictException("Upload intent is invalid.");
    }
    return requireAuthorizedTarget(
      project,
      intent.attachmentScope(),
      intent.sprintId(),
      intent.ticketId(),
      userId
    );
  }

  private ResolvedTarget requireAuthorizedTarget(
    Project project,
    AttachmentScope scope,
    UUID sprintId,
    UUID ticketId,
    UUID userId
  ) {
    ProjectMember caller = requireActiveProjectMember(project, userId);

    return switch (scope) {
      case project -> new ResolvedTarget(project, null, null);
      case sprint -> {
        if (sprintId == null) {
          throw new ConflictException("Sprint attachment is missing sprintId.");
        }
        Sprint sprint = sprintRepository
          .findByIdAndProjectId(sprintId, project.getId())
          .orElseThrow(() -> new DataNotFoundException("Sprint not found."));
        yield new ResolvedTarget(project, sprint, null);
      }
      case ticket -> {
        if (ticketId == null) {
          throw new ConflictException("Ticket attachment is missing ticketId.");
        }
        Ticket ticket = requireVisibleProjectTicket(
          project.getId(),
          ticketId,
          caller
        );
        yield new ResolvedTarget(project, null, ticket);
      }
    };
  }

  private ProjectMember requireActiveProjectMember(
    Project project,
    UUID userId
  ) {
    if (project.isArchived()) {
      throw new ForbiddenException(
        String.format(
          "Project (%s) is archived and cannot be modified.",
          project.getCodePrefix()
        )
      );
    }

    return projectMemberRepository
      .findByProjectIdAndUserId(project.getId(), userId)
      .orElseThrow(() ->
        new ForbiddenException("You're not a member of this project.")
      );
  }

  private Ticket requireVisibleProjectTicket(
    UUID projectId,
    UUID ticketId,
    ProjectMember caller
  ) {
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

    return ticket;
  }

  private AttachmentResponse toResponse(Attachment attachment) {
    return new AttachmentResponse(
      attachment.getId(),
      attachment.getProject().getId(),
      attachment.getSprint() != null ? attachment.getSprint().getId() : null,
      attachment.getTicket() != null ? attachment.getTicket().getId() : null,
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

  private record ResolvedTarget(
    Project project,
    Sprint sprint,
    Ticket ticket
  ) {}

  record AuthorizedTarget(
    UUID projectId,
    String codePrefix,
    UUID sprintId,
    UUID ticketId
  ) {}
}
