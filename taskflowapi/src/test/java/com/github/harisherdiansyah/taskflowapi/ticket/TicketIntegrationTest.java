package com.github.harisherdiansyah.taskflowapi.ticket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.github.harisherdiansyah.taskflowapi.auth.AuthenticationRepository;
import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;
import com.github.harisherdiansyah.taskflowapi.common.util.JwtUtil;
import com.github.harisherdiansyah.taskflowapi.project.Project;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMember;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMemberRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRole;
import com.github.harisherdiansyah.taskflowapi.project.dto.NewProjectRequest;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.CreateTicketRequest;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.UpdateTicketRequest;
import com.github.harisherdiansyah.taskflowapi.user.User;
import com.github.harisherdiansyah.taskflowapi.workflow.TicketStatus;
import com.github.harisherdiansyah.taskflowapi.workflow.TicketStatusRepository;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@Transactional
class TicketIntegrationTest {

  @Autowired
  private WebApplicationContext context;

  @Autowired
  private AuthenticationRepository authRepo;

  @Autowired
  private JwtUtil jwtUtil;

  @Autowired
  private ObjectMapper objectMapper;

  @Autowired
  private ProjectRepository projectRepo;

  @Autowired
  private ProjectMemberRepository projectMemberRepo;

  @Autowired
  private TicketStatusRepository ticketStatusRepo;

  @Autowired
  private TicketRepository ticketRepo;

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.webAppContextSetup(context)
      .apply(springSecurity())
      .build();
  }

  @Test
  void ticketLifecycle_supportsCreateBoardDetailPartialUpdateVisibilityAndArchiveRules()
    throws Exception {
    User admin = authRepo.saveAndFlush(
      User.builder()
        .username("tkt_admin")
        .email("tkt_admin@example.com")
        .firstName("Ticket")
        .lastName("Admin")
        .password("hashed-password")
        .build()
    );
    User member = authRepo.saveAndFlush(
      User.builder()
        .username("tkt_member")
        .email("tkt_member@example.com")
        .firstName("Ticket")
        .lastName("Member")
        .password("hashed-password")
        .build()
    );
    User outsider = authRepo.saveAndFlush(
      User.builder()
        .username("tkt_outsider")
        .email("tkt_outsider@example.com")
        .firstName("Ticket")
        .lastName("Outsider")
        .password("hashed-password")
        .build()
    );

    String adminToken = tokenFor(admin);
    String memberToken = tokenFor(member);
    String outsiderToken = tokenFor(outsider);

    mockMvc
      .perform(
        post("/api/projects")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new NewProjectRequest("Ticket Project", "TKT1", "Ticket flow")
            )
          )
      )
      .andExpect(status().isCreated());

    Project project = projectRepo.findByCodePrefix("TKT1").orElseThrow();
    ProjectMember memberMembership = projectMemberRepo.saveAndFlush(
      ProjectMember.builder()
        .project(project)
        .user(member)
        .role(ProjectRole.member)
        .build()
    );
    ProjectMember adminMembership = projectMemberRepo
      .findByProjectIdAndUserId(project.getId(), admin.getId())
      .orElseThrow();

    List<TicketStatus> statuses =
      ticketStatusRepo.findAllByProjectIdOrderBySortOrderAsc(project.getId());
    TicketStatus todoStatus = statuses.get(0);
    TicketStatus inProgressStatus = statuses.get(1);

    OffsetDateTime dueDate = OffsetDateTime.now(ZoneOffset.UTC)
      .plusDays(7)
      .withNano(0);

    // 1. Outsider cannot create or list project tickets
    mockMvc
      .perform(
        post("/api/projects/TKT1/tickets")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new CreateTicketRequest(
                "Unauthorized ticket",
                "Should fail",
                member.getId(),
                TicketPriority.medium,
                dueDate
              )
            )
          )
      )
      .andExpect(status().isForbidden());

    // 2. Admin creates first ticket (TKT1-1) assigned to member
    mockMvc
      .perform(
        post("/api/projects/TKT1/tickets")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new CreateTicketRequest(
                "Build Kanban Board",
                "## Objective\nConnect API",
                member.getId(),
                TicketPriority.high,
                dueDate
              )
            )
          )
      )
      .andExpect(status().isCreated())
      .andExpect(jsonPath("$.data.code").value("TKT1-1"))
      .andExpect(jsonPath("$.data.projectCodePrefix").value("TKT1"))
      .andExpect(jsonPath("$.data.statusId").value(todoStatus.getId().toString()))
      .andExpect(jsonPath("$.data.status").value("TODO"))
      .andExpect(jsonPath("$.data.assigneeId").value(member.getId().toString()))
      .andExpect(jsonPath("$.data.assignee").value("Ticket Member"))
      .andExpect(jsonPath("$.data.reporterId").value(admin.getId().toString()))
      .andExpect(jsonPath("$.data.reporter").value("Ticket Admin"));

    // 3. Second create increments counter atomically (TKT1-2)
    mockMvc
      .perform(
        post("/api/projects/TKT1/tickets")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new CreateTicketRequest(
                "Second Ticket",
                "Details",
                admin.getId(),
                TicketPriority.low,
                dueDate
              )
            )
          )
      )
      .andExpect(status().isCreated())
      .andExpect(jsonPath("$.data.code").value("TKT1-2"));

    // Seed a hidden ticket (isVisibleToMember = false) to verify role-based visibility
    ticketRepo.saveAndFlush(
      Ticket.builder()
        .code("TKT1-99")
        .title("Internal Audit")
        .description("Admin only")
        .priority(TicketPriority.critical)
        .dueDate(dueDate)
        .isVisibleToMember(false)
        .project(project)
        .ticketStatus(todoStatus)
        .reporter(adminMembership)
        .assignee(memberMembership)
        .build()
    );

    // 4. Board query returns all 3 tickets for admin, only 2 visible tickets for member
    mockMvc
      .perform(
        get("/api/projects/TKT1/tickets").header(
          HttpHeaders.AUTHORIZATION,
          "Bearer " + adminToken
        )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.data.workflows.length()").value(3))
      .andExpect(jsonPath("$.data.workflows[0].status").value("TODO"))
      .andExpect(jsonPath("$.data.tickets.TODO.length()").value(3));

    mockMvc
      .perform(
        get("/api/projects/TKT1/tickets").header(
          HttpHeaders.AUTHORIZATION,
          "Bearer " + memberToken
        )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.data.tickets.TODO.length()").value(2))
      .andExpect(jsonPath("$.data.tickets.TODO[0].assignee").isNotEmpty())
      .andExpect(jsonPath("$.data.tickets.TODO[0].dueDate").isNotEmpty())
      .andExpect(jsonPath("$.data.tickets.TODO[0].version").value(0));

    // 5. Detail endpoint respects membership & visibility
    mockMvc
      .perform(
        get("/api/tickets/TKT1-1").header(
          HttpHeaders.AUTHORIZATION,
          "Bearer " + memberToken
        )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.data.code").value("TKT1-1"))
      .andExpect(jsonPath("$.data.projectCodePrefix").value("TKT1"))
      .andExpect(jsonPath("$.data.assignee").value("Ticket Member"))
      .andExpect(jsonPath("$.data.reporter").value("Ticket Admin"))
      .andExpect(jsonPath("$.data.version").value(0));

    mockMvc
      .perform(
        get("/api/tickets/TKT1-99").header(
          HttpHeaders.AUTHORIZATION,
          "Bearer " + memberToken
        )
      )
      .andExpect(status().isNotFound());

    mockMvc
      .perform(
        get("/api/tickets/TKT1-99").header(
          HttpHeaders.AUTHORIZATION,
          "Bearer " + adminToken
        )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.data.title").value("Internal Audit"));

    // 6. Partial update moves status + updates title and increments version
    mockMvc
      .perform(
        patch("/api/tickets/TKT1-1")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new UpdateTicketRequest(
                "Build Kanban Board v2",
                null,
                inProgressStatus.getId(),
                admin.getId(),
                TicketPriority.critical,
                null,
                null,
                0
              )
            )
          )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.data.title").value("Build Kanban Board v2"))
      .andExpect(jsonPath("$.data.description").value("## Objective\nConnect API"))
      .andExpect(
        jsonPath("$.data.statusId").value(inProgressStatus.getId().toString())
      )
      .andExpect(jsonPath("$.data.status").value("IN PROGRESS"))
      .andExpect(jsonPath("$.data.assigneeId").value(admin.getId().toString()))
      .andExpect(jsonPath("$.data.priority").value("critical"))
      .andExpect(jsonPath("$.data.version").value(1));

    Ticket reloaded = ticketRepo.findByCode("TKT1-1").orElseThrow();
    assertNotNull(reloaded.getAssignedAt());
    assertEquals(1, reloaded.getVersion());

    // Stale version returns 409 Conflict; missing version returns 400 Bad Request
    mockMvc
      .perform(
        patch("/api/tickets/TKT1-1")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new UpdateTicketRequest(
                "Stale Edit",
                null,
                null,
                null,
                null,
                null,
                null,
                0
              )
            )
          )
      )
      .andExpect(status().isConflict());

    mockMvc
      .perform(
        patch("/api/tickets/TKT1-1")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content("{\"title\":\"Missing version\"}")
      )
      .andExpect(status().isBadRequest());

    // Member cannot update hidden ticket; outsider cannot update visible ticket (even with stale version)
    mockMvc
      .perform(
        patch("/api/tickets/TKT1-99")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new UpdateTicketRequest(
                "Hacked",
                null,
                null,
                null,
                null,
                null,
                null,
                99
              )
            )
          )
      )
      .andExpect(status().isForbidden());

    mockMvc
      .perform(
        patch("/api/tickets/TKT1-1")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new UpdateTicketRequest(
                "Hacked",
                null,
                null,
                null,
                null,
                null,
                null,
                0
              )
            )
          )
      )
      .andExpect(status().isForbidden());

    // 7. Archiving project blocks creating and updating tickets while keeping read access
    mockMvc
      .perform(
        delete("/api/projects/TKT1").header(
          HttpHeaders.AUTHORIZATION,
          "Bearer " + adminToken
        )
      )
      .andExpect(status().isOk());

    mockMvc
      .perform(
        post("/api/projects/TKT1/tickets")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new CreateTicketRequest(
                "Archived create",
                "Blocked",
                admin.getId(),
                TicketPriority.low,
                dueDate
              )
            )
          )
      )
      .andExpect(status().isForbidden());

    mockMvc
      .perform(
        patch("/api/tickets/TKT1-1")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new UpdateTicketRequest(
                "Archived edit",
                null,
                null,
                null,
                null,
                null,
                null,
                1
              )
            )
          )
      )
      .andExpect(status().isForbidden());

    mockMvc
      .perform(
        get("/api/projects/TKT1/tickets").header(
          HttpHeaders.AUTHORIZATION,
          "Bearer " + memberToken
        )
      )
      .andExpect(status().isOk());
  }

  @Test
  void updateTicket_togglesVisibilityForPrivilegedRolesOnly() throws Exception {
    User admin = authRepo.saveAndFlush(
      User.builder()
        .username("vis_admin")
        .email("vis_admin@example.com")
        .firstName("Vis")
        .lastName("Admin")
        .password("hashed-password")
        .build()
    );
    User member = authRepo.saveAndFlush(
      User.builder()
        .username("vis_member")
        .email("vis_member@example.com")
        .firstName("Vis")
        .lastName("Member")
        .password("hashed-password")
        .build()
    );

    String adminToken = tokenFor(admin);
    String memberToken = tokenFor(member);

    mockMvc
      .perform(
        post("/api/projects")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new NewProjectRequest("Visibility Project", "VIS1", "Soft delete")
            )
          )
      )
      .andExpect(status().isCreated());

    Project project = projectRepo.findByCodePrefix("VIS1").orElseThrow();
    projectMemberRepo.saveAndFlush(
      ProjectMember.builder()
        .project(project)
        .user(member)
        .role(ProjectRole.member)
        .build()
    );

    OffsetDateTime dueDate = OffsetDateTime.now(ZoneOffset.UTC)
      .plusDays(3)
      .withNano(0);

    mockMvc
      .perform(
        post("/api/projects/VIS1/tickets")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new CreateTicketRequest(
                "Sensitive Ticket",
                "Details",
                member.getId(),
                TicketPriority.medium,
                dueDate
              )
            )
          )
      )
      .andExpect(status().isCreated())
      .andExpect(jsonPath("$.data.code").value("VIS1-1"))
      .andExpect(jsonPath("$.data.isVisibleToMember").value(true));

    // Member cannot hide a ticket
    mockMvc
      .perform(
        patch("/api/tickets/VIS1-1")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new UpdateTicketRequest(
                null,
                null,
                null,
                null,
                null,
                null,
                false,
                0
              )
            )
          )
      )
      .andExpect(status().isForbidden());

    // Admin hides the ticket
    mockMvc
      .perform(
        patch("/api/tickets/VIS1-1")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new UpdateTicketRequest(
                null,
                null,
                null,
                null,
                null,
                null,
                false,
                0
              )
            )
          )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.data.isVisibleToMember").value(false))
      .andExpect(jsonPath("$.data.version").value(1));

    // Member gets 404 on detail and empty board; admin still sees it
    mockMvc
      .perform(
        get("/api/tickets/VIS1-1").header(
          HttpHeaders.AUTHORIZATION,
          "Bearer " + memberToken
        )
      )
      .andExpect(status().isNotFound());

    mockMvc
      .perform(
        get("/api/projects/VIS1/tickets").header(
          HttpHeaders.AUTHORIZATION,
          "Bearer " + memberToken
        )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.data.tickets.TODO").doesNotExist());

    mockMvc
      .perform(
        get("/api/tickets/VIS1-1").header(
          HttpHeaders.AUTHORIZATION,
          "Bearer " + adminToken
        )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.data.isVisibleToMember").value(false));

    mockMvc
      .perform(
        get("/api/projects/VIS1/tickets").header(
          HttpHeaders.AUTHORIZATION,
          "Bearer " + adminToken
        )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.data.tickets.TODO.length()").value(1))
      .andExpect(
        jsonPath("$.data.tickets.TODO[0].isVisibleToMember").value(false)
      );

    // Admin restores visibility; member can view again
    mockMvc
      .perform(
        patch("/api/tickets/VIS1-1")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new UpdateTicketRequest(
                null,
                null,
                null,
                null,
                null,
                null,
                true,
                1
              )
            )
          )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.data.isVisibleToMember").value(true))
      .andExpect(jsonPath("$.data.version").value(2));

    mockMvc
      .perform(
        get("/api/tickets/VIS1-1").header(
          HttpHeaders.AUTHORIZATION,
          "Bearer " + memberToken
        )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.data.isVisibleToMember").value(true));
  }

  @Test
  void getMyActiveTickets_filtersDoneHiddenArchivedAndSortsByPriorityDescWithPagination()
    throws Exception {
    User admin = authRepo.saveAndFlush(
      User.builder()
        .username("myt_admin")
        .email("myt_admin@example.com")
        .firstName("My")
        .lastName("Admin")
        .password("hashed-password")
        .build()
    );
    User member = authRepo.saveAndFlush(
      User.builder()
        .username("myt_member")
        .email("myt_member@example.com")
        .firstName("My")
        .lastName("Member")
        .password("hashed-password")
        .build()
    );

    String adminToken = tokenFor(admin);
    String memberToken = tokenFor(member);

    mockMvc
      .perform(
        post("/api/projects")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new NewProjectRequest("Active Project", "MYT1", "Active flow")
            )
          )
      )
      .andExpect(status().isCreated());

    mockMvc
      .perform(
        post("/api/projects")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new NewProjectRequest("Archived Project", "MYT2", "Archived flow")
            )
          )
      )
      .andExpect(status().isCreated());

    Project activeProject = projectRepo.findByCodePrefix("MYT1").orElseThrow();
    Project archivedProject = projectRepo
      .findByCodePrefix("MYT2")
      .orElseThrow();

    ProjectMember activeAdmin = projectMemberRepo
      .findByProjectIdAndUserId(activeProject.getId(), admin.getId())
      .orElseThrow();
    ProjectMember activeMember = projectMemberRepo.saveAndFlush(
      ProjectMember.builder()
        .project(activeProject)
        .user(member)
        .role(ProjectRole.member)
        .build()
    );
    ProjectMember archivedAdmin = projectMemberRepo
      .findByProjectIdAndUserId(archivedProject.getId(), admin.getId())
      .orElseThrow();
    ProjectMember archivedMember = projectMemberRepo.saveAndFlush(
      ProjectMember.builder()
        .project(archivedProject)
        .user(member)
        .role(ProjectRole.member)
        .build()
    );

    List<TicketStatus> activeStatuses =
      ticketStatusRepo.findAllByProjectIdOrderBySortOrderAsc(
        activeProject.getId()
      );
    TicketStatus todoStatus = activeStatuses.get(0);
    TicketStatus inProgressStatus = activeStatuses.get(1);
    TicketStatus doneStatus = activeStatuses.get(2);

    TicketStatus archivedTodoStatus = ticketStatusRepo
      .findAllByProjectIdOrderBySortOrderAsc(archivedProject.getId())
      .get(0);

    OffsetDateTime dueDate = OffsetDateTime.now(ZoneOffset.UTC)
      .plusDays(5)
      .withNano(0);

    // 4 visible non-done tickets assigned to member with unsorted priorities
    ticketRepo.saveAllAndFlush(
      List.of(
        Ticket.builder()
          .code("MYT1-1")
          .title("Low Task")
          .description("desc")
          .priority(TicketPriority.low)
          .dueDate(dueDate)
          .isVisibleToMember(true)
          .project(activeProject)
          .ticketStatus(todoStatus)
          .reporter(activeAdmin)
          .assignee(activeMember)
          .build(),
        Ticket.builder()
          .code("MYT1-2")
          .title("Critical Task")
          .description("desc")
          .priority(TicketPriority.critical)
          .dueDate(dueDate)
          .isVisibleToMember(true)
          .project(activeProject)
          .ticketStatus(inProgressStatus)
          .reporter(activeAdmin)
          .assignee(activeMember)
          .build(),
        Ticket.builder()
          .code("MYT1-3")
          .title("Medium Task")
          .description("desc")
          .priority(TicketPriority.medium)
          .dueDate(dueDate)
          .isVisibleToMember(true)
          .project(activeProject)
          .ticketStatus(todoStatus)
          .reporter(activeAdmin)
          .assignee(activeMember)
          .build(),
        Ticket.builder()
          .code("MYT1-4")
          .title("High Task")
          .description("desc")
          .priority(TicketPriority.high)
          .dueDate(dueDate)
          .isVisibleToMember(true)
          .project(activeProject)
          .ticketStatus(todoStatus)
          .reporter(activeAdmin)
          .assignee(activeMember)
          .build(),
        // Excluded: done ticket
        Ticket.builder()
          .code("MYT1-5")
          .title("Done Critical")
          .description("desc")
          .priority(TicketPriority.critical)
          .dueDate(dueDate)
          .isVisibleToMember(true)
          .project(activeProject)
          .ticketStatus(doneStatus)
          .reporter(activeAdmin)
          .assignee(activeMember)
          .build(),
        // Excluded for member: hidden ticket
        Ticket.builder()
          .code("MYT1-6")
          .title("Hidden Critical")
          .description("desc")
          .priority(TicketPriority.critical)
          .dueDate(dueDate)
          .isVisibleToMember(false)
          .project(activeProject)
          .ticketStatus(todoStatus)
          .reporter(activeAdmin)
          .assignee(activeMember)
          .build(),
        // Excluded: assigned to admin, not member
        Ticket.builder()
          .code("MYT1-7")
          .title("Admin Task")
          .description("desc")
          .priority(TicketPriority.critical)
          .dueDate(dueDate)
          .isVisibleToMember(true)
          .project(activeProject)
          .ticketStatus(todoStatus)
          .reporter(activeAdmin)
          .assignee(activeAdmin)
          .build(),
        // Excluded: archived project
        Ticket.builder()
          .code("MYT2-1")
          .title("Archived Critical")
          .description("desc")
          .priority(TicketPriority.critical)
          .dueDate(dueDate)
          .isVisibleToMember(true)
          .project(archivedProject)
          .ticketStatus(archivedTodoStatus)
          .reporter(archivedAdmin)
          .assignee(archivedMember)
          .build()
      )
    );

    mockMvc
      .perform(
        delete("/api/projects/MYT2").header(
          HttpHeaders.AUTHORIZATION,
          "Bearer " + adminToken
        )
      )
      .andExpect(status().isOk());

    // Page 0: critical, high
    mockMvc
      .perform(
        get("/api/tickets/me")
          .param("page", "0")
          .param("size", "2")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.data.page").value(0))
      .andExpect(jsonPath("$.data.size").value(2))
      .andExpect(jsonPath("$.data.totalItems").value(4))
      .andExpect(jsonPath("$.data.totalPages").value(2))
      .andExpect(jsonPath("$.data.hasNext").value(true))
      .andExpect(jsonPath("$.data.hasPrevious").value(false))
      .andExpect(jsonPath("$.data.items.length()").value(2))
      .andExpect(jsonPath("$.data.items[0].code").value("MYT1-2"))
      .andExpect(jsonPath("$.data.items[0].priority").value("critical"))
      .andExpect(jsonPath("$.data.items[0].status").value("IN PROGRESS"))
      .andExpect(jsonPath("$.data.items[1].code").value("MYT1-4"))
      .andExpect(jsonPath("$.data.items[1].priority").value("high"));

    // Page 1: medium, low
    mockMvc
      .perform(
        get("/api/tickets/me")
          .param("page", "1")
          .param("size", "2")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.data.page").value(1))
      .andExpect(jsonPath("$.data.hasNext").value(false))
      .andExpect(jsonPath("$.data.hasPrevious").value(true))
      .andExpect(jsonPath("$.data.items.length()").value(2))
      .andExpect(jsonPath("$.data.items[0].code").value("MYT1-3"))
      .andExpect(jsonPath("$.data.items[0].priority").value("medium"))
      .andExpect(jsonPath("$.data.items[1].code").value("MYT1-1"))
      .andExpect(jsonPath("$.data.items[1].priority").value("low"));

    // Invalid page param returns 400
    mockMvc
      .perform(
        get("/api/tickets/me")
          .param("page", "-1")
          .param("size", "10")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
      )
      .andExpect(status().isBadRequest());
  }

  private String tokenFor(User user) {
    return jwtUtil.generateAccessToken(
      UserPrincipal.builder()
        .id(user.getId())
        .username(user.getUsername())
        .email(user.getEmail())
        .build()
    );
  }
}
