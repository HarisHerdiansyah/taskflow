package com.github.harisherdiansyah.taskflowapi.ticket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import com.github.harisherdiansyah.taskflowapi.ticket.dto.ProjectTicketResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.ProjectTicketsBoardResponse;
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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TicketServiceTest {

  @Mock
  private ProjectMemberRepository projectMemberRepository;

  @Mock
  private ProjectRepository projectRepository;

  @Mock
  private TicketRepository ticketRepository;

  @Mock
  private TicketStatusRepository ticketStatusRepository;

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
      ticketRepository,
      ticketStatusRepository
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
  void getProjectTickets_groupsTicketsByStatusName() {
    List<BoardStatusResponse> statuses = List.of(
      new BoardStatusResponse(todoStatus.getId(), "TODO", 0, "#64748B", false),
      new BoardStatusResponse(doneStatus.getId(), "DONE", 2, "#0D9488", true)
    );
    OffsetDateTime dueDate = OffsetDateTime.now(ZoneOffset.UTC).plusDays(3);
    List<ProjectTicketResponse> tickets = List.of(
      new ProjectTicketResponse(
        UUID.randomUUID(),
        "TF-1",
        "Setup API",
        TicketPriority.high,
        "TODO",
        "John Member",
        dueDate,
        0
      ),
      new ProjectTicketResponse(
        UUID.randomUUID(),
        "TF-2",
        "Ship UI",
        TicketPriority.low,
        "DONE",
        null,
        dueDate,
        2
      )
    );

    when(ticketRepository.findBoardStatuses("TF")).thenReturn(statuses);
    when(
      ticketRepository.findProjectTickets(
        eq("TF"),
        eq(reporterUser.getId()),
        eq(List.of(ProjectRole.admin, ProjectRole.maintainer))
      )
    ).thenReturn(tickets);

    ProjectTicketsBoardResponse result = service.getProjectTickets(
      "TF",
      reporterUser.getId()
    );

    assertEquals(2, result.workflows().size());
    assertEquals(1, result.tickets().get("TODO").size());
    assertEquals("TF-1", result.tickets().get("TODO").getFirst().code());
    assertEquals(1, result.tickets().get("DONE").size());
  }

  @Test
  void createTicket_resolvesMembersAtomicallyIncrementsCounterAndReturnsDetail() {
    OffsetDateTime dueDate = OffsetDateTime.now(ZoneOffset.UTC).plusDays(3);
    CreateTicketRequest request = new CreateTicketRequest(
      "  Build Ticket API  ",
      "  Implement endpoints  ",
      assigneeUser.getId(),
      TicketPriority.high,
      dueDate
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
  }

  @Test
  void createTicket_rejectsAssigneeOutsideProject() {
    UUID strangerId = UUID.randomUUID();
    CreateTicketRequest request = new CreateTicketRequest(
      "Build Ticket API",
      "Details",
      strangerId,
      TicketPriority.medium,
      OffsetDateTime.now(ZoneOffset.UTC).plusDays(2)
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
        new UpdateTicketRequest("New", null, null, null, null, null, 0)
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
        new UpdateTicketRequest("Stale Edit", null, null, null, null, null, 0)
      )
    );

    // Archived project blocks update even if version is stale
    project.setStatus(ProjectStatus.archived);
    assertThrows(ForbiddenException.class, () ->
      service.updateTicket(
        "TF-1",
        reporterUser.getId(),
        new UpdateTicketRequest("Blocked", null, null, null, null, null, 0)
      )
    );
  }
}
