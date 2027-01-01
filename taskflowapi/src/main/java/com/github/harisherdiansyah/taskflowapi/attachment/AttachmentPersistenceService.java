package com.github.harisherdiansyah.taskflowapi.attachment;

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

  private final ProjectRepository projectRepository;
  private final ProjectMemberRepository projectMemberRepository;
  private final SprintRepository sprintRepository;
  private final TicketRepository ticketRepository;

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
    ProjectMember caller = requireActiveProjectMember(project, userId);

    return switch (scope) {
      case project -> new AuthorizedTarget(
        project.getId(),
        project.getCodePrefix(),
        null,
        null
      );
      case sprint -> {
        Sprint sprint = sprintRepository
          .findByIdAndProjectId(sprintId, project.getId())
          .orElseThrow(() -> new DataNotFoundException("Sprint not found."));
        yield new AuthorizedTarget(
          project.getId(),
          project.getCodePrefix(),
          sprint.getId(),
          null
        );
      }
      case ticket -> {
        Ticket ticket = requireVisibleProjectTicket(
          project.getId(),
          ticketId,
          caller
        );
        yield new AuthorizedTarget(
          project.getId(),
          project.getCodePrefix(),
          null,
          ticket.getId()
        );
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

  record AuthorizedTarget(
    UUID projectId,
    String codePrefix,
    UUID sprintId,
    UUID ticketId
  ) {}
}
