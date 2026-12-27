package com.github.harisherdiansyah.taskflowapi.ticket;

import com.github.harisherdiansyah.taskflowapi.common.exception.ConflictException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import com.github.harisherdiansyah.taskflowapi.project.Project;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMember;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMemberRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRole;
import com.github.harisherdiansyah.taskflowapi.project.ProjectStatus;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.BoardStatusResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.CreateTicketRequest;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.MyTicketResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.MyTicketsPageResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.ProjectTicketResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.ProjectTicketsBoardResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.TicketInfoResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.UpdateTicketRequest;
import com.github.harisherdiansyah.taskflowapi.user.User;
import com.github.harisherdiansyah.taskflowapi.workflow.TicketStatus;
import com.github.harisherdiansyah.taskflowapi.workflow.TicketStatusRepository;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Coordinates ticket creation, board querying, detail retrieval, and partial
 * updates within a project.
 */
@Service
@RequiredArgsConstructor
public class TicketService {

  private static final List<ProjectRole> PRIVILEGED_ROLES = List.of(
    ProjectRole.admin,
    ProjectRole.maintainer
  );

  private final ProjectMemberRepository projectMemberRepository;
  private final ProjectRepository projectRepository;
  private final TicketRepository ticketRepository;
  private final TicketStatusRepository ticketStatusRepository;
  private final ApplicationEventPublisher eventPublisher;

  /** Returns project workflow columns and visible tickets grouped by status name. */
  @Transactional(readOnly = true)
  public ProjectTicketsBoardResponse getProjectTickets(
    String codePrefix,
    UUID userId
  ) {
    List<BoardStatusResponse> workflows = ticketRepository.findBoardStatuses(
      codePrefix
    );
    List<ProjectTicketResponse> tickets = ticketRepository.findProjectTickets(
      codePrefix,
      userId,
      PRIVILEGED_ROLES
    );

    Map<String, List<ProjectTicketResponse>> ticketsGrouped = tickets
      .stream()
      .collect(
        Collectors.groupingBy(
          ProjectTicketResponse::status,
          LinkedHashMap::new,
          Collectors.toList()
        )
      );

    return new ProjectTicketsBoardResponse(workflows, ticketsGrouped);
  }

  /** Returns a paginated list of non-done, visible tickets assigned to {@code userId} across active projects. */
  @Transactional(readOnly = true)
  public MyTicketsPageResponse getMyActiveTickets(
    UUID userId,
    int page,
    int size
  ) {
    Pageable pageable = PageRequest.of(page, size);
    Page<MyTicketResponse> result = ticketRepository.findMyActiveTickets(
      userId,
      ProjectStatus.archived,
      PRIVILEGED_ROLES,
      pageable
    );
    return new MyTicketsPageResponse(
      result.getContent(),
      result.getNumber(),
      result.getSize(),
      result.getTotalElements(),
      result.getTotalPages(),
      result.hasNext(),
      result.hasPrevious()
    );
  }

  /** Creates a new ticket in the project's initial workflow stage. */
  @Transactional
  public TicketInfoResponse createTicket(
    String codePrefix,
    UUID userId,
    CreateTicketRequest request
  ) {
    Project project = projectRepository
      .findByCodePrefix(codePrefix)
      .orElseThrow(() ->
        new DataNotFoundException(
          String.format("Project (%s) not found.", codePrefix)
        )
      );

    if (project.isArchived()) {
      throw new ForbiddenException(
        String.format(
          "Project (%s) is archived and cannot be modified.",
          codePrefix
        )
      );
    }

    ProjectMember reporter = projectMemberRepository
      .findByProjectIdAndUserId(project.getId(), userId)
      .orElseThrow(() ->
        new ForbiddenException("You're not a member of this project.")
      );

    ProjectMember assignee = null;
    if (request.assigneeId() != null) {
      assignee = projectMemberRepository
        .findByProjectIdAndUserId(project.getId(), request.assigneeId())
        .orElseThrow(() ->
          new DataNotFoundException("Assignee is not a member of this project.")
        );
    }

    TicketStatus initialStatus = ticketStatusRepository
      .findFirstByProjectIdOrderBySortOrderAsc(project.getId())
      .orElseThrow(() ->
        new DataNotFoundException(
          "Project has no workflow statuses configured."
        )
      );

    Integer nextCounter = ticketRepository.incrementAndGetTicketCounter(
      codePrefix
    );
    if (nextCounter == null) {
      throw new DataNotFoundException(
        String.format("Project (%s) not found.", codePrefix)
      );
    }

    Ticket ticket = Ticket.builder()
      .code(String.format("%s-%d", project.getCodePrefix(), nextCounter))
      .title(request.title().trim())
      .description(request.description().trim())
      .priority(request.priority())
      .dueDate(request.dueDate())
      .assignedAt(assignee != null ? OffsetDateTime.now(ZoneOffset.UTC) : null)
      .project(project)
      .reporter(reporter)
      .assignee(assignee)
      .ticketStatus(initialStatus)
      .build();

    Ticket saved = ticketRepository.saveAndFlush(ticket);
    publishAssignmentIfEligible(saved, assignee, reporter);
    return toTicketInfoResponse(saved);
  }

  /** Returns ticket details if the caller has access to the owning project and ticket. */
  @Transactional(readOnly = true)
  public TicketInfoResponse getTicketDetail(String ticketCode, UUID userId) {
    return ticketRepository
      .findTicketDetail(ticketCode, userId, PRIVILEGED_ROLES)
      .orElseThrow(() ->
        new DataNotFoundException("Ticket not found or access denied.")
      );
  }

  /** Applies partial updates to a ticket in an active project. */
  @Transactional
  public TicketInfoResponse updateTicket(
    String ticketCode,
    UUID userId,
    UpdateTicketRequest request
  ) {
    Ticket ticket = ticketRepository
      .findByCode(ticketCode)
      .orElseThrow(() -> new DataNotFoundException("Ticket not found."));

    Project project = ticket.getProject();
    ProjectMember caller = projectMemberRepository
      .findByProjectIdAndUserId(project.getId(), userId)
      .orElseThrow(() ->
        new ForbiddenException("You're not a member of this project.")
      );

    if (project.isArchived()) {
      throw new ForbiddenException(
        String.format(
          "Project (%s) is archived and cannot be modified.",
          project.getCodePrefix()
        )
      );
    }

    if (!ticket.isVisibleToMember() && caller.getRole() == ProjectRole.member) {
      throw new ForbiddenException("You're not allowed to update this ticket.");
    }

    if (!request.version().equals(ticket.getVersion())) {
      throw new ConflictException(
        "Ticket has been modified by another user. Please refresh and try again."
      );
    }

    if (request.title() != null) {
      ticket.setTitle(request.title().trim());
    }
    if (request.description() != null) {
      ticket.setDescription(request.description().trim());
    }
    if (request.statusId() != null) {
      TicketStatus targetStatus = ticketStatusRepository
        .findByIdAndProjectId(request.statusId(), project.getId())
        .orElseThrow(() ->
          new DataNotFoundException("Ticket status not found.")
        );
      ticket.setTicketStatus(targetStatus);
    }
    ProjectMember reassignedTo = null;
    if (request.assigneeId() != null) {
      UUID previousAssigneeUserId = ticket.getAssignee() != null &&
        ticket.getAssignee().getUser() != null
        ? ticket.getAssignee().getUser().getId()
        : null;
      ProjectMember assignee = projectMemberRepository
        .findByProjectIdAndUserId(project.getId(), request.assigneeId())
        .orElseThrow(() ->
          new DataNotFoundException("Assignee is not a member of this project.")
        );
      if (!request.assigneeId().equals(previousAssigneeUserId)) {
        ticket.setAssignee(assignee);
        ticket.setAssignedAt(OffsetDateTime.now(ZoneOffset.UTC));
        reassignedTo = assignee;
      }
    }
    if (request.priority() != null) {
      ticket.setPriority(request.priority());
    }
    if (request.dueDate() != null) {
      ticket.setDueDate(request.dueDate());
    }
    if (request.isVisibleToMember() != null) {
      if (caller.getRole() == ProjectRole.member) {
        throw new ForbiddenException(
          "Only project admins and maintainers can change ticket visibility."
        );
      }
      ticket.setVisibleToMember(request.isVisibleToMember());
    }

    Ticket saved = ticketRepository.saveAndFlush(ticket);
    publishAssignmentIfEligible(saved, reassignedTo, caller);
    return toTicketInfoResponse(saved);
  }

  private void publishAssignmentIfEligible(
    Ticket ticket,
    ProjectMember assignee,
    ProjectMember actor
  ) {
    if (assignee == null) {
      return;
    }
    User assigneeUser = assignee.getUser();
    if (assigneeUser == null || assigneeUser.getEmail() == null) {
      return;
    }
    User actorUser = actor != null ? actor.getUser() : null;
    if (actorUser != null && assigneeUser.getId().equals(actorUser.getId())) {
      return;
    }
    if (
      !ticket.isVisibleToMember() && assignee.getRole() == ProjectRole.member
    ) {
      return;
    }

    eventPublisher.publishEvent(
      new TicketAssignedEvent(
        ticket.getCode(),
        ticket.getTitle(),
        ticket.getProject().getName(),
        ticket.getPriority(),
        ticket.getDueDate(),
        assigneeUser.getEmail(),
        formatFullName(assigneeUser),
        actorUser != null ? formatFullName(actorUser) : "A team member"
      )
    );
  }

  private TicketInfoResponse toTicketInfoResponse(Ticket ticket) {
    ProjectMember assignee = ticket.getAssignee();
    ProjectMember reporter = ticket.getReporter();
    User assigneeUser = assignee != null ? assignee.getUser() : null;
    User reporterUser = reporter != null ? reporter.getUser() : null;

    return new TicketInfoResponse(
      ticket.getId(),
      ticket.getCode(),
      ticket.getProject().getCodePrefix(),
      ticket.getTitle(),
      ticket.getDescription(),
      ticket.getTicketStatus().getId(),
      ticket.getTicketStatus().getName(),
      assigneeUser != null ? assigneeUser.getId() : null,
      assigneeUser != null ? formatFullName(assigneeUser) : null,
      reporterUser != null ? reporterUser.getId() : null,
      reporterUser != null ? formatFullName(reporterUser) : null,
      ticket.getPriority(),
      ticket.getDueDate(),
      ticket.getVersion(),
      ticket.isVisibleToMember()
    );
  }

  private String formatFullName(User user) {
    return user.getFirstName() + " " + user.getLastName();
  }
}
