package com.github.harisherdiansyah.taskflowapi.project;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.github.harisherdiansyah.taskflowapi.auth.AuthenticationRepository;
import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;
import com.github.harisherdiansyah.taskflowapi.common.util.JwtUtil;
import com.github.harisherdiansyah.taskflowapi.project.dto.NewProjectRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.SprintRequest;
import com.github.harisherdiansyah.taskflowapi.ticket.Ticket;
import com.github.harisherdiansyah.taskflowapi.ticket.TicketPriority;
import com.github.harisherdiansyah.taskflowapi.ticket.TicketRepository;
import com.github.harisherdiansyah.taskflowapi.user.User;
import com.github.harisherdiansyah.taskflowapi.workflow.TicketStatus;
import com.github.harisherdiansyah.taskflowapi.workflow.TicketStatusRepository;
import jakarta.persistence.EntityManager;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@Transactional
class SprintIntegrationTest {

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
  private SprintRepository sprintRepo;

  @Autowired
  private TicketStatusRepository ticketStatusRepo;

  @Autowired
  private TicketRepository ticketRepo;

  @Autowired
  private EntityManager entityManager;

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.webAppContextSetup(context)
      .apply(springSecurity())
      .build();
  }

  @Test
  void sprintLifecycle_enforcesRolesSingleActiveArchiveAndTicketSetNullOnDelete()
    throws Exception {
    User admin = authRepo.saveAndFlush(
      User.builder()
        .username("spr_admin")
        .email("spr_admin@example.com")
        .firstName("Sprint")
        .lastName("Admin")
        .password("hashed-password")
        .build()
    );
    User maintainer = authRepo.saveAndFlush(
      User.builder()
        .username("spr_maint")
        .email("spr_maint@example.com")
        .firstName("Sprint")
        .lastName("Maintainer")
        .password("hashed-password")
        .build()
    );
    User member = authRepo.saveAndFlush(
      User.builder()
        .username("spr_member")
        .email("spr_member@example.com")
        .firstName("Sprint")
        .lastName("Member")
        .password("hashed-password")
        .build()
    );

    String adminToken = tokenFor(admin);
    String maintainerToken = tokenFor(maintainer);
    String memberToken = tokenFor(member);

    mockMvc
      .perform(
        post("/api/projects")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new NewProjectRequest("Sprint Project", "SPR1", "Sprint flow")
            )
          )
      )
      .andExpect(status().isCreated());

    Project project = projectRepo.findByCodePrefix("SPR1").orElseThrow();
    ProjectMember adminMember = projectMemberRepo
      .findByProjectIdAndUserId(project.getId(), admin.getId())
      .orElseThrow();
    projectMemberRepo.saveAndFlush(
      ProjectMember.builder()
        .project(project)
        .user(maintainer)
        .role(ProjectRole.maintainer)
        .build()
    );
    projectMemberRepo.saveAndFlush(
      ProjectMember.builder()
        .project(project)
        .user(member)
        .role(ProjectRole.member)
        .build()
    );

    OffsetDateTime s1Start = OffsetDateTime.of(
      2026,
      12,
      1,
      0,
      0,
      0,
      0,
      ZoneOffset.UTC
    );
    OffsetDateTime s1End = OffsetDateTime.of(
      2026,
      12,
      15,
      0,
      0,
      0,
      0,
      ZoneOffset.UTC
    );
    OffsetDateTime s2Start = OffsetDateTime.of(
      2026,
      12,
      16,
      0,
      0,
      0,
      0,
      ZoneOffset.UTC
    );
    OffsetDateTime s2End = OffsetDateTime.of(
      2026,
      12,
      30,
      0,
      0,
      0,
      0,
      ZoneOffset.UTC
    );

    // 1. Member cannot create sprints
    mockMvc
      .perform(
        post("/api/projects/SPR1/sprints")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new SprintRequest(
                "Sprint 1",
                "Blocked",
                s1Start,
                s1End,
                SprintStatus.active
              )
            )
          )
      )
      .andExpect(status().isForbidden());

    // 2. Maintainer creates active Sprint 1
    String sprint1Body = mockMvc
      .perform(
        post("/api/projects/SPR1/sprints")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + maintainerToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new SprintRequest(
                "Sprint 1",
                "Core API",
                s1Start,
                s1End,
                SprintStatus.active
              )
            )
          )
      )
      .andExpect(status().isCreated())
      .andExpect(jsonPath("$.data.title").value("Sprint 1"))
      .andExpect(jsonPath("$.data.status").value("active"))
      .andReturn()
      .getResponse()
      .getContentAsString();
    UUID sprint1Id = UUID.fromString(
      objectMapper.readTree(sprint1Body).path("data").path("id").asString()
    );

    // 3. Creating a second active sprint fails with 409 Conflict
    mockMvc
      .perform(
        post("/api/projects/SPR1/sprints")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new SprintRequest(
                "Sprint 2",
                "Second active",
                s2Start,
                s2End,
                SprintStatus.active
              )
            )
          )
      )
      .andExpect(status().isConflict());

    // 4. Creating planned Sprint 2 succeeds; member can list sprints
    String sprint2Body = mockMvc
      .perform(
        post("/api/projects/SPR1/sprints")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new SprintRequest(
                "Sprint 2",
                "UI Polish",
                s2Start,
                s2End,
                SprintStatus.planned
              )
            )
          )
      )
      .andExpect(status().isCreated())
      .andExpect(jsonPath("$.data.status").value("planned"))
      .andReturn()
      .getResponse()
      .getContentAsString();
    JsonNode s2Node = objectMapper.readTree(sprint2Body);
    UUID sprint2Id = UUID.fromString(s2Node.path("data").path("id").asString());

    mockMvc
      .perform(
        get("/api/projects/SPR1/sprints").header(
          HttpHeaders.AUTHORIZATION,
          "Bearer " + memberToken
        )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.data.length()").value(2))
      .andExpect(jsonPath("$.data[0].title").value("Sprint 2"))
      .andExpect(jsonPath("$.data[1].title").value("Sprint 1"));

    // 5. Completing Sprint 1 allows activating Sprint 2
    mockMvc
      .perform(
        put("/api/projects/SPR1/sprints/" + sprint1Id)
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + maintainerToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new SprintRequest(
                "Sprint 1",
                "Core API done",
                s1Start,
                s1End,
                SprintStatus.completed
              )
            )
          )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.data.status").value("completed"));

    mockMvc
      .perform(
        put("/api/projects/SPR1/sprints/" + sprint2Id)
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + maintainerToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new SprintRequest(
                "Sprint 2",
                "UI Polish active",
                s2Start,
                s2End,
                SprintStatus.active
              )
            )
          )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.data.status").value("active"));

    // 6. Deleting a sprint linked to a ticket sets ticket.sprint_id to null (ON DELETE SET NULL)
    Sprint sprint2Entity = sprintRepo.findById(sprint2Id).orElseThrow();
    TicketStatus todoStatus = ticketStatusRepo
      .findAllByProjectIdOrderBySortOrderAsc(project.getId())
      .getFirst();
    ticketRepo.saveAndFlush(
      Ticket.builder()
        .code("SPR1-1")
        .title("Linked Ticket")
        .description("desc")
        .priority(TicketPriority.medium)
        .dueDate(s2End)
        .project(project)
        .ticketStatus(todoStatus)
        .sprint(sprint2Entity)
        .reporter(adminMember)
        .assignee(adminMember)
        .build()
    );

    mockMvc
      .perform(
        delete("/api/projects/SPR1/sprints/" + sprint2Id).header(
          HttpHeaders.AUTHORIZATION,
          "Bearer " + maintainerToken
        )
      )
      .andExpect(status().isOk());

    entityManager.clear();
    Ticket reloaded = ticketRepo.findByCode("SPR1-1").orElseThrow();
    assertNull(reloaded.getSprint());

    // 7. Archived project blocks creating/updating/deleting sprints while keeping GET
    mockMvc
      .perform(
        delete("/api/projects/SPR1").header(
          HttpHeaders.AUTHORIZATION,
          "Bearer " + adminToken
        )
      )
      .andExpect(status().isOk());

    mockMvc
      .perform(
        post("/api/projects/SPR1/sprints")
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new SprintRequest(
                "Sprint 3",
                "Blocked",
                s2Start,
                s2End,
                SprintStatus.planned
              )
            )
          )
      )
      .andExpect(status().isForbidden());

    mockMvc
      .perform(
        get("/api/projects/SPR1/sprints").header(
          HttpHeaders.AUTHORIZATION,
          "Bearer " + memberToken
        )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.data.length()").value(1));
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
