package com.github.harisherdiansyah.taskflowapi.ticket;

import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ConflictException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import com.github.harisherdiansyah.taskflowapi.project.Project;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMember;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMemberRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRole;
import com.github.harisherdiansyah.taskflowapi.project.ProjectStatus;
import com.github.harisherdiansyah.taskflowapi.project.Sprint;
import com.github.harisherdiansyah.taskflowapi.project.SprintRepository;
import com.github.harisherdiansyah.taskflowapi.project.SprintStatus;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.BoardActiveSprintResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.BoardStatusResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.CommentRequest;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.CommentResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.CreateTicketRequest;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.MyTicketResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.MyTicketsPageResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.ProjectTicketListItemResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.ProjectTicketResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.ProjectTicketsBoardResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.ProjectTicketsPageResponse;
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
  private final SprintRepository sprintRepository;
  private final TicketRepository ticketRepository;
  private final TicketStatusRepository ticketStatusRepository;
  private final CommentRepository commentRepository;
  private final ApplicationEventPublisher eventPublisher;

  /** Returns project workflow columns, active sprint metadata, and visible active-sprint tickets grouped by status name. */
  @Transactional(readOnly = true)
  public ProjectTicketsBoardResponse getProjectTickets(
    String codePrefix,
    UUID userId
  ) {
    List<BoardStatusResponse> workflows = ticketRepository.findBoardStatuses(
      codePrefix
    );
    Sprint activeSprint = sprintRepository
      .findByProjectCodePrefixAndStatus(codePrefix, SprintStatus.active)
      .orElse(null);

    if (activeSprint == null) {
      return new ProjectTicketsBoardResponse(workflows, Map.of(), null);
    }

    List<ProjectTicketResponse> tickets = ticketRepository.findProjectTickets(
      codePrefix,
      activeSprint.getId(),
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

    BoardActiveSprintResponse activeSprintResponse =
      new BoardActiveSprintResponse(
        activeSprint.getId(),
        activeSprint.getTitle(),
        activeSprint.getStartDate(),
        activeSprint.getEndDate()
      );

    return new ProjectTicketsBoardResponse(
      workflows,
      ticketsGrouped,
      activeSprintResponse
    );
  }

  /** Returns a paginated list of all visible project tickets (across sprints and backlog) with optional filters. */
  @Transactional(readOnly = true)
  public ProjectTicketsPageResponse getProjectTicketList(
    String codePrefix,
    UUID userId,
    int page,
    int size,
    UUID sprintId,
    UUID statusId,
    TicketPriority priority,
    OffsetDateTime dueFrom,
    OffsetDateTime dueTo
  ) {
    if (dueFrom != null && dueTo != null && dueFrom.isAfter(dueTo)) {
      throw new BadRequestException("dueFrom must not be after dueTo.");
    }

    Pageable pageable = PageRequest.of(page, size);
    Page<ProjectTicketListItemResponse> result =
      ticketRepository.findProjectTicketList(
        codePrefix,
        userId,
        PRIVILEGED_ROLES,
        sprintId,
        statusId,
        priority,
        dueFrom,
        dueTo,
        pageable
      );
    return new ProjectTicketsPageResponse(
      result.getContent(),
      result.getNumber(),
      result.getSize(),
      result.getTotalElements(),
      result.getTotalPages(),
      result.hasNext(),
      result.hasPrevious()
    );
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

    Sprint sprint =
      request.sprintId() != null
        ? resolveAssignableSprint(request.sprintId(), project.getId())
        : null;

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
      .sprint(sprint)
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
      UUID previousAssigneeUserId =
        ticket.getAssignee() != null && ticket.getAssignee().getUser() != null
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
    if (
      Boolean.TRUE.equals(request.clearSprint()) && request.sprintId() != null
    ) {
      throw new BadRequestException(
        "Cannot specify both sprintId and clearSprint."
      );
    }
    if (Boolean.TRUE.equals(request.clearSprint())) {
      ticket.setSprint(null);
    } else if (request.sprintId() != null) {
      ticket.setSprint(
        resolveAssignableSprint(request.sprintId(), project.getId())
      );
    }

    Ticket saved = ticketRepository.saveAndFlush(ticket);
    publishAssignmentIfEligible(saved, reassignedTo, caller);
    return toTicketInfoResponse(saved);
  }

  @Transactional(readOnly = true)
  public List<CommentResponse> getTicketComments(String ticketCode, UUID userId) {
    Ticket ticket = requireTicket(ticketCode);
    ProjectMember caller = requireTicketMember(ticket, userId);
    requireTicketVisibleToMember(ticket, caller);
    return ticketRepository.findCommentsByTicketCode(ticketCode);
  }

  @Transactional
  public CommentResponse createTicketComment(
    String ticketCode,
    CommentRequest request,
    UUID userId
  ) {
    Ticket ticket = requireTicket(ticketCode);
    ProjectMember sender = requireTicketMember(ticket, userId);
    requireTicketVisibleToMember(ticket, sender);
    requireProjectActive(ticket.getProject());

    Comment comment = Comment.builder()
      .ticket(ticket)
      .sender(sender)
      .content(request.comment().trim())
      .build();

    return toCommentResponse(commentRepository.saveAndFlush(comment));
  }

  @Transactional
  public CommentResponse updateTicketComment(
    String ticketCode,
    UUID commentId,
    CommentRequest request,
    UUID userId
  ) {
    Ticket ticket = requireTicket(ticketCode);
    ProjectMember caller = requireTicketMember(ticket, userId);
    requireTicketVisibleToMember(ticket, caller);
    requireProjectActive(ticket.getProject());

    Comment comment = commentRepository
      .findByIdAndTicketId(commentId, ticket.getId())
      .orElseThrow(() -> new DataNotFoundException("Comment not found."));

    if (
      comment.getSender() == null ||
      !comment.getSender().getUser().getId().equals(userId)
    ) {
      throw new ForbiddenException("Only the comment author can edit it.");
    }

    comment.setContent(request.comment().trim());
    comment.setEdited(true);
    return toCommentResponse(commentRepository.saveAndFlush(comment));
  }

  private Ticket requireTicket(String ticketCode) {
    return ticketRepository
      .findByCode(ticketCode)
      .orElseThrow(() -> new DataNotFoundException("Ticket not found."));
  }

  private ProjectMember requireTicketMember(Ticket ticket, UUID userId) {
    return projectMemberRepository
      .findByProjectIdAndUserId(ticket.getProject().getId(), userId)
      .orElseThrow(() ->
        new DataNotFoundException("Ticket not found or access denied.")
      );
  }

  private void requireTicketVisibleToMember(
    Ticket ticket,
    ProjectMember member
  ) {
    if (
      !ticket.isVisibleToMember() && member.getRole() == ProjectRole.member
    ) {
      throw new DataNotFoundException("Ticket not found or access denied.");
    }
  }

  private void requireProjectActive(Project project) {
    if (project.isArchived()) {
      throw new ForbiddenException(
        String.format(
          "Project (%s) is archived and cannot be modified.",
          project.getCodePrefix()
        )
      );
    }
  }

  private CommentResponse toCommentResponse(Comment comment) {
    ProjectMember sender = comment.getSender();
    User senderUser = sender != null ? sender.getUser() : null;
    return new CommentResponse(
      comment.getId(),
      comment.getTicket().getCode(),
      senderUser != null ? senderUser.getId() : null,
      senderUser != null ? formatFullName(senderUser) : "Former member",
      comment.getContent(),
      comment.isEdited(),
      comment.getCreatedAt(),
      comment.getUpdatedAt()
    );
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

  private Sprint resolveAssignableSprint(UUID sprintId, UUID projectId) {
    Sprint sprint = sprintRepository
      .findByIdAndProjectId(sprintId, projectId)
      .orElseThrow(() -> new DataNotFoundException("Sprint not found."));
    if (sprint.getStatus() == SprintStatus.completed) {
      throw new BadRequestException(
        "Cannot assign a ticket to a completed sprint."
      );
    }
    return sprint;
  }

  private TicketInfoResponse toTicketInfoResponse(Ticket ticket) {
    ProjectMember assignee = ticket.getAssignee();
    ProjectMember reporter = ticket.getReporter();
    User assigneeUser = assignee != null ? assignee.getUser() : null;
    User reporterUser = reporter != null ? reporter.getUser() : null;
    Sprint sprint = ticket.getSprint();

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
      ticket.isVisibleToMember(),
      sprint != null ? sprint.getId() : null,
      sprint != null ? sprint.getTitle() : null
    );
  }

  private String formatFullName(User user) {
    return user.getFirstName() + " " + user.getLastName();
  }
}
