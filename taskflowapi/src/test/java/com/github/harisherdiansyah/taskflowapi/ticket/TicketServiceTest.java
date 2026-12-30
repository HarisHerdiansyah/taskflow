package com.github.harisherdiansyah.taskflowapi.ticket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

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
import com.github.harisherdiansyah.taskflowapi.ticket.dto.CommentRequest;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.CommentResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.BoardStatusResponse;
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
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class TicketServiceTest {

  @Mock
  private ProjectMemberRepository projectMemberRepository;

  @Mock
  private ProjectRepository projectRepository;

  @Mock
  private SprintRepository sprintRepository;

  @Mock
  private TicketRepository ticketRepository;

  @Mock
  private TicketStatusRepository ticketStatusRepository;

  @Mock
  private CommentRepository commentRepository;

  @Mock
  private ApplicationEventPublisher eventPublisher;

  private TicketService service;
  private UUID projectId;
  private Project project;
  private User reporterUser;
  private User assigneeUser;
  private ProjectMember reporterMember;
  private ProjectMember assigneeMember;
  private TicketStatus todoStatus;
  private TicketStatus doneStatus;

  @BeforeEach
  void setUp() {
    service = new TicketService(
      projectMemberRepository,
      projectRepository,
      sprintRepository,
      ticketRepository,
      ticketStatusRepository,
      commentRepository,
      eventPublisher
    );

    projectId = UUID.randomUUID();
    project = Project.builder()
      .id(projectId)
      .codePrefix("TF")
      .name("Taskflow")
      .status(ProjectStatus.on_going)
      .build();

    reporterUser = User.builder()
      .id(UUID.randomUUID())
      .firstName("Jane")
      .lastName("Admin")
      .username("jane")
      .email("jane@example.com")
      .build();

    assigneeUser = User.builder()
      .id(UUID.randomUUID())
      .firstName("John")
      .lastName("Member")
      .username("john")
      .email("john@example.com")
      .build();

    reporterMember = ProjectMember.builder()
      .id(UUID.randomUUID())
      .project(project)
      .user(reporterUser)
      .role(ProjectRole.admin)
      .build();

    assigneeMember = ProjectMember.builder()
      .id(UUID.randomUUID())
      .project(project)
      .user(assigneeUser)
      .role(ProjectRole.member)
      .build();

    todoStatus = TicketStatus.builder()
      .id(UUID.randomUUID())
      .project(project)
      .name("TODO")
      .sortOrder(0)
      .colorHex("#64748B")
      .isDone(false)
      .build();

    doneStatus = TicketStatus.builder()
      .id(UUID.randomUUID())
      .project(project)
      .name("DONE")
      .sortOrder(2)
      .colorHex("#0D9488")
      .isDone(true)
      .build();
  }

  @Test
  void createTicketComment_savesTrimmedContentAndReturnsResponse() {
    UUID ticketId = UUID.randomUUID();
    UUID commentId = UUID.randomUUID();
    OffsetDateTime createdAt = OffsetDateTime.now(ZoneOffset.UTC);
    OffsetDateTime updatedAt = OffsetDateTime.now(ZoneOffset.UTC);
    Ticket ticket = Ticket.builder()
      .id(ticketId)
      .code("TF-1")
      .project(project)
      .ticketStatus(todoStatus)
      .title("Test ticket")
      .priority(TicketPriority.medium)
      .dueDate(updatedAt.plusDays(1))
      .build();
    when(ticketRepository.findByCode("TF-1")).thenReturn(Optional.of(ticket));
    when(
      projectMemberRepository.findByProjectIdAndUserId(
        projectId,
        reporterUser.getId()
      )
    ).thenReturn(Optional.of(reporterMember));
    when(commentRepository.saveAndFlush(any(Comment.class))).thenAnswer(invocation -> {
      Comment comment = invocation.getArgument(0);
      comment.setId(commentId);
      comment.setCreatedAt(createdAt);
      comment.setUpdatedAt(updatedAt);
      return comment;
    });

    CommentResponse response = service.createTicketComment(
      "TF-1",
      new CommentRequest("  Comment text  "),
      reporterUser.getId()
    );

    assertEquals(commentId, response.id());
    assertEquals("TF-1", response.ticketCode());
    assertEquals(reporterUser.getId(), response.senderId());
    assertEquals("Jane Admin", response.senderName());
    assertEquals("Comment text", response.content());
    assertFalse(response.isEdited());
    assertEquals(createdAt, response.createdAt());
    assertEquals(updatedAt, response.updatedAt());
  }

  @Test
  void updateTicketComment_rejectsNonAuthor() {
    UUID ticketId = UUID.randomUUID();
    UUID commentId = UUID.randomUUID();
    Ticket ticket = Ticket.builder()
      .id(ticketId)
      .code("TF-1")
      .project(project)
      .ticketStatus(todoStatus)
      .title("Test ticket")
      .priority(TicketPriority.medium)
      .dueDate(OffsetDateTime.now(ZoneOffset.UTC).plusDays(1))
      .build();
    Comment comment = Comment.builder()
      .id(commentId)
      .ticket(ticket)
      .sender(reporterMember)
      .content("Original text")
      .build();
    when(ticketRepository.findByCode("TF-1")).thenReturn(Optional.of(ticket));
    when(
      projectMemberRepository.findByProjectIdAndUserId(
        projectId,
        assigneeUser.getId()
      )
    ).thenReturn(Optional.of(assigneeMember));
    when(commentRepository.findByIdAndTicketId(commentId, ticketId))
      .thenReturn(Optional.of(comment));

    assertThrows(
      ForbiddenException.class,
      () ->
        service.updateTicketComment(
          "TF-1",
          commentId,
          new CommentRequest("Unauthorized edit"),
          assigneeUser.getId()
        )
    );
    verify(commentRepository, never()).saveAndFlush(any(Comment.class));
  }

  @Test
  void getProjectTickets_groupsActiveSprintTicketsByStatusName() {
    List<BoardStatusResponse> statuses = List.of(
      new BoardStatusResponse(todoStatus.getId(), "TODO", 0, "#64748B", false),
      new BoardStatusResponse(doneStatus.getId(), "DONE", 2, "#0D9488", true)
    );
    OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
    Sprint activeSprint = Sprint.builder()
      .id(UUID.randomUUID())
      .project(project)
      .title("Sprint 1")
      .description("Current work")
      .status(SprintStatus.active)
      .startDate(now.minusDays(2))
      .endDate(now.plusDays(12))
      .build();

    OffsetDateTime dueDate = now.plusDays(3);
    List<ProjectTicketResponse> tickets = List.of(
      new ProjectTicketResponse(
        UUID.randomUUID(),
        "TF-1",
        "Setup API",
        TicketPriority.high,
        "TODO",
        "John Member",
        dueDate,
        0,
        true
      ),
      new ProjectTicketResponse(
        UUID.randomUUID(),
        "TF-2",
        "Ship UI",
        TicketPriority.low,
        "DONE",
        null,
        dueDate,
        2,
        true
      )
    );

    when(ticketRepository.findBoardStatuses("TF")).thenReturn(statuses);
    when(
      sprintRepository.findByProjectCodePrefixAndStatus(
        "TF",
        SprintStatus.active
      )
    ).thenReturn(Optional.of(activeSprint));
    when(
      ticketRepository.findProjectTickets(
        eq("TF"),
        eq(activeSprint.getId()),
        eq(reporterUser.getId()),
        eq(List.of(ProjectRole.admin, ProjectRole.maintainer))
      )
    ).thenReturn(tickets);

    ProjectTicketsBoardResponse result = service.getProjectTickets(
      "TF",
      reporterUser.getId()
    );

    assertEquals(2, result.workflows().size());
    assertNotNull(result.activeSprint());
    assertEquals(activeSprint.getId(), result.activeSprint().id());
    assertEquals("Sprint 1", result.activeSprint().title());
    assertEquals(1, result.tickets().get("TODO").size());
    assertEquals("TF-1", result.tickets().get("TODO").getFirst().code());
    assertEquals(1, result.tickets().get("DONE").size());
  }

  @Test
  void getProjectTickets_returnsEmptyMapWhenNoActiveSprint() {
    List<BoardStatusResponse> statuses = List.of(
      new BoardStatusResponse(todoStatus.getId(), "TODO", 0, "#64748B", false)
    );
    when(ticketRepository.findBoardStatuses("TF")).thenReturn(statuses);
    when(
      sprintRepository.findByProjectCodePrefixAndStatus(
        "TF",
        SprintStatus.active
      )
    ).thenReturn(Optional.empty());

    ProjectTicketsBoardResponse result = service.getProjectTickets(
      "TF",
      reporterUser.getId()
    );

    assertEquals(1, result.workflows().size());
    assertTrue(result.tickets().isEmpty());
    assertNull(result.activeSprint());
    verify(ticketRepository, never()).findProjectTickets(
      any(),
      any(),
      any(),
      any()
    );
  }

  @Test
  void getProjectTicketList_returnsMappedPaginatedResponse() {
    OffsetDateTime dueDate = OffsetDateTime.now(ZoneOffset.UTC).plusDays(3);
    List<ProjectTicketListItemResponse> items = List.of(
      new ProjectTicketListItemResponse(
        UUID.randomUUID(),
        null,
        "TF-5",
        "Backlog item",
        "TODO",
        "#64748B",
        TicketPriority.medium,
        "John Member",
        "Jane Admin",
        dueDate,
        true
      )
    );
    PageRequest pageable = PageRequest.of(0, 10);
    Page<ProjectTicketListItemResponse> pageResult = new PageImpl<>(
      items,
      pageable,
      1
    );

    when(
      ticketRepository.findProjectTicketList(
        "TF",
        reporterUser.getId(),
        List.of(ProjectRole.admin, ProjectRole.maintainer),
        null,
        null,
        null,
        null,
        null,
        pageable
      )
    ).thenReturn(pageResult);

    ProjectTicketsPageResponse response = service.getProjectTicketList(
      "TF",
      reporterUser.getId(),
      0,
      10,
      null,
      null,
      null,
      null,
      null
    );

    assertEquals(1, response.items().size());
    assertNull(response.items().getFirst().sprint());
    assertEquals("TF-5", response.items().getFirst().code());
    assertEquals(0, response.page());
    assertEquals(10, response.size());
    assertEquals(1L, response.totalItems());
    assertEquals(1, response.totalPages());
    assertFalse(response.hasNext());
    assertFalse(response.hasPrevious());
  }

  @Test
  void createTicket_resolvesMembersAtomicallyIncrementsCounterAndReturnsDetail() {
    OffsetDateTime dueDate = OffsetDateTime.now(ZoneOffset.UTC).plusDays(3);
    CreateTicketRequest request = new CreateTicketRequest(
      "  Build Ticket API  ",
      "  Implement endpoints  ",
      assigneeUser.getId(),
      TicketPriority.high,
      dueDate,
      null
    );

    when(projectRepository.findByCodePrefix("TF")).thenReturn(
      Optional.of(project)
    );
    when(
      projectMemberRepository.findByProjectIdAndUserId(
        projectId,
        reporterUser.getId()
      )
    ).thenReturn(Optional.of(reporterMember));
    when(
      projectMemberRepository.findByProjectIdAndUserId(
        projectId,
        assigneeUser.getId()
      )
    ).thenReturn(Optional.of(assigneeMember));
    when(
      ticketStatusRepository.findFirstByProjectIdOrderBySortOrderAsc(projectId)
    ).thenReturn(Optional.of(todoStatus));
    when(ticketRepository.incrementAndGetTicketCounter("TF")).thenReturn(1);
    when(ticketRepository.saveAndFlush(any(Ticket.class))).thenAnswer(inv -> {
      Ticket saved = inv.getArgument(0);
      saved.setId(UUID.randomUUID());
      return saved;
    });

    TicketInfoResponse response = service.createTicket(
      "TF",
      reporterUser.getId(),
      request
    );

    assertNotNull(response.id());
    assertEquals("TF-1", response.code());
    assertEquals("TF", response.projectCodePrefix());
    assertEquals("Build Ticket API", response.title());
    assertEquals("Implement endpoints", response.description());
    assertEquals(todoStatus.getId(), response.statusId());
    assertEquals("TODO", response.status());
    assertEquals(assigneeUser.getId(), response.assigneeId());
    assertEquals("John Member", response.assignee());
    assertEquals(reporterUser.getId(), response.reporterId());
    assertEquals("Jane Admin", response.reporter());
    assertEquals(TicketPriority.high, response.priority());
    assertEquals(dueDate, response.dueDate());

    ArgumentCaptor<TicketAssignedEvent> eventCaptor = ArgumentCaptor.forClass(
      TicketAssignedEvent.class
    );
    verify(eventPublisher).publishEvent(eventCaptor.capture());
    TicketAssignedEvent event = eventCaptor.getValue();
    assertEquals("TF-1", event.ticketCode());
    assertEquals("Build Ticket API", event.ticketTitle());
    assertEquals("Taskflow", event.projectName());
    assertEquals("john@example.com", event.assigneeEmail());
    assertEquals("John Member", event.assigneeName());
    assertEquals("Jane Admin", event.assignedByName());
  }

  @Test
  void createTicket_skipsAssignmentEventOnSelfAssign() {
    OffsetDateTime dueDate = OffsetDateTime.now(ZoneOffset.UTC).plusDays(3);
    CreateTicketRequest request = new CreateTicketRequest(
      "Self-assigned task",
      "Details",
      reporterUser.getId(),
      TicketPriority.medium,
      dueDate,
      null
    );

    when(projectRepository.findByCodePrefix("TF")).thenReturn(
      Optional.of(project)
    );
    when(
      projectMemberRepository.findByProjectIdAndUserId(
        projectId,
        reporterUser.getId()
      )
    ).thenReturn(Optional.of(reporterMember));
    when(
      ticketStatusRepository.findFirstByProjectIdOrderBySortOrderAsc(projectId)
    ).thenReturn(Optional.of(todoStatus));
    when(ticketRepository.incrementAndGetTicketCounter("TF")).thenReturn(2);
    when(ticketRepository.saveAndFlush(any(Ticket.class))).thenAnswer(inv -> {
      Ticket saved = inv.getArgument(0);
      saved.setId(UUID.randomUUID());
      return saved;
    });

    service.createTicket("TF", reporterUser.getId(), request);

    verify(eventPublisher, never()).publishEvent(any());
  }

  @Test
  void createTicket_rejectsAssigneeOutsideProject() {
    UUID strangerId = UUID.randomUUID();
    CreateTicketRequest request = new CreateTicketRequest(
      "Build Ticket API",
      "Details",
      strangerId,
      TicketPriority.medium,
      OffsetDateTime.now(ZoneOffset.UTC).plusDays(2),
      null
    );

    when(projectRepository.findByCodePrefix("TF")).thenReturn(
      Optional.of(project)
    );
    when(
      projectMemberRepository.findByProjectIdAndUserId(
        projectId,
        reporterUser.getId()
      )
    ).thenReturn(Optional.of(reporterMember));
    when(
      projectMemberRepository.findByProjectIdAndUserId(projectId, strangerId)
    ).thenReturn(Optional.empty());

    assertThrows(DataNotFoundException.class, () ->
      service.createTicket("TF", reporterUser.getId(), request)
    );
    verify(ticketRepository, never()).incrementAndGetTicketCounter(any());
    verify(ticketRepository, never()).saveAndFlush(any());
  }

  @Test
  void updateTicket_appliesPartialFieldsAndEnforcesVisibilityAndArchiveRules() {
    Ticket existing = Ticket.builder()
      .id(UUID.randomUUID())
      .code("TF-1")
      .title("Old Title")
      .description("Old Description")
      .priority(TicketPriority.low)
      .dueDate(OffsetDateTime.now(ZoneOffset.UTC).plusDays(5))
      .isVisibleToMember(false)
      .project(project)
      .ticketStatus(todoStatus)
      .reporter(reporterMember)
      .assignee(assigneeMember)
      .version(0)
      .build();

    when(ticketRepository.findByCode("TF-1")).thenReturn(Optional.of(existing));

    // Plain member cannot update hidden ticket
    when(
      projectMemberRepository.findByProjectIdAndUserId(
        projectId,
        assigneeUser.getId()
      )
    ).thenReturn(Optional.of(assigneeMember));

    assertThrows(ForbiddenException.class, () ->
      service.updateTicket(
        "TF-1",
        assigneeUser.getId(),
        new UpdateTicketRequest(
          "New",
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          0
        )
      )
    );

    // Admin updates status and title partially
    when(
      projectMemberRepository.findByProjectIdAndUserId(
        projectId,
        reporterUser.getId()
      )
    ).thenReturn(Optional.of(reporterMember));
    when(
      ticketStatusRepository.findByIdAndProjectId(doneStatus.getId(), projectId)
    ).thenReturn(Optional.of(doneStatus));
    when(ticketRepository.saveAndFlush(any(Ticket.class))).thenAnswer(inv -> {
      Ticket t = inv.getArgument(0);
      t.setVersion(1);
      return t;
    });

    TicketInfoResponse updated = service.updateTicket(
      "TF-1",
      reporterUser.getId(),
      new UpdateTicketRequest(
        "  Updated Title  ",
        null,
        doneStatus.getId(),
        null,
        TicketPriority.critical,
        null,
        null,
        null,
        null,
        0
      )
    );

    assertEquals("Updated Title", updated.title());
    assertEquals("Old Description", updated.description());
    assertEquals(doneStatus.getId(), updated.statusId());
    assertEquals("DONE", updated.status());
    assertEquals(TicketPriority.critical, updated.priority());
    assertEquals(1, updated.version());

    // Stale version fails with ConflictException
    assertThrows(ConflictException.class, () ->
      service.updateTicket(
        "TF-1",
        reporterUser.getId(),
        new UpdateTicketRequest(
          "Stale Edit",
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          0
        )
      )
    );

    // Archived project blocks update even if version is stale
    project.setStatus(ProjectStatus.archived);
    assertThrows(ForbiddenException.class, () ->
      service.updateTicket(
        "TF-1",
        reporterUser.getId(),
        new UpdateTicketRequest(
          "Blocked",
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          0
        )
      )
    );
  }

  @Test
  void updateTicket_publishesAssignmentEventOnlyOnValidReassignment() {
    Ticket ticket = Ticket.builder()
      .id(UUID.randomUUID())
      .code("TF-1")
      .title("Board API")
      .description("Details")
      .priority(TicketPriority.high)
      .dueDate(OffsetDateTime.now(ZoneOffset.UTC).plusDays(5))
      .isVisibleToMember(true)
      .project(project)
      .ticketStatus(todoStatus)
      .reporter(reporterMember)
      .assignee(reporterMember)
      .version(0)
      .build();

    when(ticketRepository.findByCode("TF-1")).thenReturn(Optional.of(ticket));
    when(
      projectMemberRepository.findByProjectIdAndUserId(
        projectId,
        reporterUser.getId()
      )
    ).thenReturn(Optional.of(reporterMember));
    when(
      projectMemberRepository.findByProjectIdAndUserId(
        projectId,
        assigneeUser.getId()
      )
    ).thenReturn(Optional.of(assigneeMember));
    when(ticketRepository.saveAndFlush(any(Ticket.class))).thenAnswer(inv -> {
      Ticket t = inv.getArgument(0);
      t.setVersion(t.getVersion() + 1);
      return t;
    });

    // Reassigning visible ticket to another member publishes event
    service.updateTicket(
      "TF-1",
      reporterUser.getId(),
      new UpdateTicketRequest(
        null,
        null,
        null,
        assigneeUser.getId(),
        null,
        null,
        null,
        null,
        null,
        0
      )
    );

    ArgumentCaptor<TicketAssignedEvent> eventCaptor = ArgumentCaptor.forClass(
      TicketAssignedEvent.class
    );
    verify(eventPublisher, times(1)).publishEvent(eventCaptor.capture());
    assertEquals("john@example.com", eventCaptor.getValue().assigneeEmail());
    assertEquals("Jane Admin", eventCaptor.getValue().assignedByName());

    // Repeating the same assignee does not publish another event
    service.updateTicket(
      "TF-1",
      reporterUser.getId(),
      new UpdateTicketRequest(
        null,
        null,
        null,
        assigneeUser.getId(),
        null,
        null,
        null,
        null,
        null,
        1
      )
    );

    // Self-assigning does not publish an event
    service.updateTicket(
      "TF-1",
      reporterUser.getId(),
      new UpdateTicketRequest(
        null,
        null,
        null,
        reporterUser.getId(),
        null,
        null,
        null,
        null,
        null,
        2
      )
    );

    // Reassigning a hidden ticket to a plain member does not publish an event
    ticket.setVisibleToMember(false);
    service.updateTicket(
      "TF-1",
      reporterUser.getId(),
      new UpdateTicketRequest(
        null,
        null,
        null,
        assigneeUser.getId(),
        null,
        null,
        null,
        null,
        null,
        3
      )
    );

    verifyNoMoreInteractions(eventPublisher);
  }

  @Test
  void getMyActiveTickets_returnsMappedPaginatedResponse() {
    OffsetDateTime dueDate = OffsetDateTime.now(ZoneOffset.UTC).plusDays(2);
    List<MyTicketResponse> items = List.of(
      new MyTicketResponse(
        "TF-3",
        "Critical bug",
        "IN PROGRESS",
        TicketPriority.critical,
        dueDate
      )
    );
    PageRequest pageable = PageRequest.of(1, 5);
    Page<MyTicketResponse> pageResult = new PageImpl<>(items, pageable, 12);

    when(
      ticketRepository.findMyActiveTickets(
        reporterUser.getId(),
        ProjectStatus.archived,
        List.of(ProjectRole.admin, ProjectRole.maintainer),
        pageable
      )
    ).thenReturn(pageResult);

    MyTicketsPageResponse response = service.getMyActiveTickets(
      reporterUser.getId(),
      1,
      5
    );

    assertEquals(1, response.items().size());
    assertEquals("TF-3", response.items().getFirst().code());
    assertEquals(1, response.page());
    assertEquals(5, response.size());
    assertEquals(12L, response.totalItems());
    assertEquals(3, response.totalPages());
    assertTrue(response.hasNext());
    assertTrue(response.hasPrevious());
    assertFalse(response.items().isEmpty());
  }

  @Test
  void updateTicket_enforcesRoleRulesForVisibilityToggle() {
    Ticket ticket = Ticket.builder()
      .id(UUID.randomUUID())
      .code("TF-1")
      .title("Internal Ticket")
      .description("Details")
      .priority(TicketPriority.medium)
      .dueDate(OffsetDateTime.now(ZoneOffset.UTC).plusDays(5))
      .isVisibleToMember(true)
      .project(project)
      .ticketStatus(todoStatus)
      .reporter(reporterMember)
      .assignee(assigneeMember)
      .version(0)
      .build();

    when(ticketRepository.findByCode("TF-1")).thenReturn(Optional.of(ticket));
    when(
      projectMemberRepository.findByProjectIdAndUserId(
        projectId,
        assigneeUser.getId()
      )
    ).thenReturn(Optional.of(assigneeMember));

    assertThrows(ForbiddenException.class, () ->
      service.updateTicket(
        "TF-1",
        assigneeUser.getId(),
        new UpdateTicketRequest(
          null,
          null,
          null,
          null,
          null,
          null,
          false,
          null,
          null,
          0
        )
      )
    );
    verify(ticketRepository, never()).saveAndFlush(any());

    when(
      projectMemberRepository.findByProjectIdAndUserId(
        projectId,
        reporterUser.getId()
      )
    ).thenReturn(Optional.of(reporterMember));
    when(ticketRepository.saveAndFlush(any(Ticket.class))).thenAnswer(inv -> {
      Ticket t = inv.getArgument(0);
      t.setVersion(t.getVersion() + 1);
      return t;
    });

    TicketInfoResponse hidden = service.updateTicket(
      "TF-1",
      reporterUser.getId(),
      new UpdateTicketRequest(
        null,
        null,
        null,
        null,
        null,
        null,
        false,
        null,
        null,
        0
      )
    );
    assertFalse(hidden.isVisibleToMember());

    TicketInfoResponse restored = service.updateTicket(
      "TF-1",
      reporterUser.getId(),
      new UpdateTicketRequest(
        null,
        null,
        null,
        null,
        null,
        null,
        true,
        null,
        null,
        1
      )
    );
    assertTrue(restored.isVisibleToMember());
  }

  @Test
  void sprintAssignment_allowsPlannedAndActiveRejectsCompletedAndSupportsClearing() {
    Sprint plannedSprint = Sprint.builder()
      .id(UUID.randomUUID())
      .project(project)
      .title("Sprint 2")
      .status(SprintStatus.planned)
      .startDate(OffsetDateTime.now(ZoneOffset.UTC).plusDays(7))
      .endDate(OffsetDateTime.now(ZoneOffset.UTC).plusDays(21))
      .build();
    Sprint completedSprint = Sprint.builder()
      .id(UUID.randomUUID())
      .project(project)
      .title("Sprint 0")
      .status(SprintStatus.completed)
      .startDate(OffsetDateTime.now(ZoneOffset.UTC).minusDays(14))
      .endDate(OffsetDateTime.now(ZoneOffset.UTC).minusDays(1))
      .build();

    Ticket ticket = Ticket.builder()
      .id(UUID.randomUUID())
      .code("TF-10")
      .title("Sprint ticket")
      .description("Details")
      .priority(TicketPriority.medium)
      .dueDate(OffsetDateTime.now(ZoneOffset.UTC).plusDays(5))
      .isVisibleToMember(true)
      .project(project)
      .ticketStatus(todoStatus)
      .reporter(reporterMember)
      .assignee(assigneeMember)
      .version(0)
      .build();

    when(ticketRepository.findByCode("TF-10")).thenReturn(Optional.of(ticket));
    when(
      projectMemberRepository.findByProjectIdAndUserId(
        projectId,
        assigneeUser.getId()
      )
    ).thenReturn(Optional.of(assigneeMember));
    when(
      sprintRepository.findByIdAndProjectId(plannedSprint.getId(), projectId)
    ).thenReturn(Optional.of(plannedSprint));
    when(
      sprintRepository.findByIdAndProjectId(completedSprint.getId(), projectId)
    ).thenReturn(Optional.of(completedSprint));
    when(ticketRepository.saveAndFlush(any(Ticket.class))).thenAnswer(inv -> {
      Ticket t = inv.getArgument(0);
      t.setVersion(t.getVersion() + 1);
      return t;
    });

    // Reject completed sprint
    assertThrows(BadRequestException.class, () ->
      service.updateTicket(
        "TF-10",
        assigneeUser.getId(),
        new UpdateTicketRequest(
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          completedSprint.getId(),
          null,
          0
        )
      )
    );

    // Reject conflicting sprintId + clearSprint=true
    assertThrows(BadRequestException.class, () ->
      service.updateTicket(
        "TF-10",
        assigneeUser.getId(),
        new UpdateTicketRequest(
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          plannedSprint.getId(),
          true,
          0
        )
      )
    );

    // Member can assign ticket to planned sprint
    TicketInfoResponse assigned = service.updateTicket(
      "TF-10",
      assigneeUser.getId(),
      new UpdateTicketRequest(
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        plannedSprint.getId(),
        null,
        0
      )
    );
    assertEquals(plannedSprint.getId(), assigned.sprintId());
    assertEquals("Sprint 2", assigned.sprintTitle());

    // Member can move ticket back to backlog
    TicketInfoResponse cleared = service.updateTicket(
      "TF-10",
      assigneeUser.getId(),
      new UpdateTicketRequest(
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        true,
        1
      )
    );
    assertNull(cleared.sprintId());
    assertNull(cleared.sprintTitle());
  }
}
