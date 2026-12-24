package com.github.harisherdiansyah.taskflowapi.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

import com.github.harisherdiansyah.taskflowapi.auth.AuthenticationRepository;
import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;
import com.github.harisherdiansyah.taskflowapi.common.util.JwtUtil;
import com.github.harisherdiansyah.taskflowapi.project.dto.KickMemberRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.NewProjectRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.TransferAdminRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.UpdateMemberRoleRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.UpdateProjectRequest;
import com.github.harisherdiansyah.taskflowapi.ticket.TicketStatus;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.CreateTicketStatusRequest;
import com.github.harisherdiansyah.taskflowapi.user.User;

import jakarta.persistence.EntityManager;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@Transactional
class ProjectIntegrationTest {

  @Autowired
  private WebApplicationContext context;

  @Autowired
  private AuthenticationRepository authRepo;

  @Autowired
  private JwtUtil jwtUtil;

  @Autowired
  private ObjectMapper objectMapper;

  @Autowired
  private EntityManager entityManager;

  @Autowired
  private ProjectRepository projectRepo;

  @Autowired
  private ProjectMemberRepository projectMemberRepo;

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.webAppContextSetup(context)
        .apply(springSecurity())
        .build();
  }

  @Test
  void corsPreflight_allowsConfiguredFrontendOriginWithCredentials() throws Exception {
    mockMvc.perform(options("/api/auth/login")
            .header(HttpHeaders.ORIGIN, "http://localhost:3000")
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Content-Type, Authorization"))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000"))
        .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"));
  }

  @Test
  void projectEndpoints_requireAuthenticationAndReturnNormalized401() throws Exception {
    mockMvc.perform(get("/api/projects/TFC"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.status").value(401))
        .andExpect(jsonPath("$.path").value("/api/projects/TFC"));
  }

  @Test
  void createGetInfoAndGetMembers_workEndToEndAgainstPostgres() throws Exception {
    User user = authRepo.saveAndFlush(User.builder()
        .username("integration_user")
        .email("integration_user@example.com")
        .firstName("Haris")
        .lastName("Herdiansyah")
        .password("hashed-password")
        .build());

    String accessToken = jwtUtil.generateAccessToken(UserPrincipal.builder()
        .id(user.getId())
        .username(user.getUsername())
        .email(user.getEmail())
        .build());

    NewProjectRequest createRequest = new NewProjectRequest(
        "Taskflow Integration",
        "TFINT",
        "End-to-end project integration test");

    mockMvc.perform(post("/api/projects")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(createRequest)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.success").value(true));

    mockMvc.perform(post("/api/projects")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(createRequest)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.status").value(409));

    mockMvc.perform(get("/api/projects/TFINT")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.name").value("Taskflow Integration"))
        .andExpect(jsonPath("$.data.status").value("on_going"));

    mockMvc.perform(get("/api/projects/TFINT/members")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data[0].userName").value("Haris Herdiansyah"))
        .andExpect(jsonPath("$.data[0].email").value("integration_user@example.com"))
        .andExpect(jsonPath("$.data[0].role").value("admin"))
        .andExpect(jsonPath("$.data[0].joinedAt").exists());

    mockMvc.perform(get("/api/projects")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data[0].projectName").value("Taskflow Integration"))
        .andExpect(jsonPath("$.data[0].codePrefix").value("TFINT"))
        .andExpect(jsonPath("$.data[0].description").value("End-to-end project integration test"))
        .andExpect(jsonPath("$.data[0].projectStatus").value("on_going"))
        .andExpect(jsonPath("$.data[0].totalTicket").value(0))
        .andExpect(jsonPath("$.data[0].totalMember").value(1));

    List<TicketStatus> statuses = entityManager
        .createQuery(
            "SELECT ts FROM TicketStatus ts WHERE ts.project.codePrefix = :codePrefix ORDER BY ts.sortOrder ASC",
            TicketStatus.class)
        .setParameter("codePrefix", "TFINT")
        .getResultList();

    assertEquals(3, statuses.size());
    assertEquals("TODO", statuses.get(0).getName());
    assertFalse(statuses.get(0).isDone());
    assertEquals("#64748B", statuses.get(0).getColorHex());
    assertEquals("IN PROGRESS", statuses.get(1).getName());
    assertFalse(statuses.get(1).isDone());
    assertEquals("#2563EB", statuses.get(1).getColorHex());
    assertEquals("DONE", statuses.get(2).getName());
    assertTrue(statuses.get(2).isDone());
    assertEquals("#0D9488", statuses.get(2).getColorHex());
  }

  @Test
  void updateArchiveUnarchiveAndArchivedGuard_workEndToEndAgainstPostgres() throws Exception {
    User user = authRepo.saveAndFlush(User.builder()
        .username("archive_user")
        .email("archive_user@example.com")
        .firstName("Haris")
        .lastName("Herdiansyah")
        .password("hashed-password")
        .build());

    String accessToken = jwtUtil.generateAccessToken(UserPrincipal.builder()
        .id(user.getId())
        .username(user.getUsername())
        .email(user.getEmail())
        .build());

    mockMvc.perform(post("/api/projects")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new NewProjectRequest("Old Archive", "ARCH1", "First project"))))
        .andExpect(status().isCreated());

    mockMvc.perform(post("/api/projects")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new NewProjectRequest("Active Project", "ACTV1", "Second project"))))
        .andExpect(status().isCreated());

    // Update metadata and reject archived status via PATCH (Option 1)
    mockMvc.perform(patch("/api/projects/ARCH1")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(
                new UpdateProjectRequest("Updated Archive", "Updated desc", ProjectStatus.on_hold))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.name").value("Updated Archive"))
        .andExpect(jsonPath("$.data.status").value("on_hold"));

    mockMvc.perform(patch("/api/projects/ARCH1")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(
                new UpdateProjectRequest("Updated Archive", "Updated desc", ProjectStatus.archived))))
        .andExpect(status().isBadRequest());

    // Archive via DELETE (soft-archive, row stays in DB and moves to last in dashboard)
    mockMvc.perform(delete("/api/projects/ARCH1")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));

    mockMvc.perform(get("/api/projects/ARCH1")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("archived"));

    mockMvc.perform(get("/api/projects")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data[0].codePrefix").value("ACTV1"))
        .andExpect(jsonPath("$.data[1].codePrefix").value("ARCH1"))
        .andExpect(jsonPath("$.data[1].projectStatus").value("archived"));

    // @projectAuth blocks mutating endpoints on archived projects
    mockMvc.perform(patch("/api/projects/ARCH1")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(
                new UpdateProjectRequest("Blocked", "Blocked", ProjectStatus.on_going))))
        .andExpect(status().isForbidden());

    mockMvc.perform(post("/api/projects/ARCH1/statuses")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new CreateTicketStatusRequest("QA", "#9333EA", false))))
        .andExpect(status().isForbidden());

    // Read-only workflow remains accessible
    mockMvc.perform(get("/api/projects/ARCH1/statuses")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
        .andExpect(status().isOk());

    // Unarchive restores to on_going and re-enables updates
    mockMvc.perform(post("/api/projects/ARCH1/unarchive")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("on_going"));

    mockMvc.perform(patch("/api/projects/ARCH1")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(
                new UpdateProjectRequest("Restored Name", "Restored desc", ProjectStatus.done))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("done"));

    // Verify @PreAuthorize("@projectAuth...") role checks end-to-end
    User secondUser = authRepo.saveAndFlush(User.builder()
        .username("project_viewer")
        .email("project_viewer@example.com")
        .firstName("Budi")
        .lastName("Member")
        .password("hashed-password")
        .build());

    String secondToken = jwtUtil.generateAccessToken(UserPrincipal.builder()
        .id(secondUser.getId())
        .username(secondUser.getUsername())
        .email(secondUser.getEmail())
        .build());

    // Non-member receives 403 on project read endpoints
    mockMvc.perform(get("/api/projects/ARCH1")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + secondToken))
        .andExpect(status().isForbidden());

    mockMvc.perform(get("/api/projects/ARCH1/statuses")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + secondToken))
        .andExpect(status().isForbidden());

    // Grant member role -> read endpoints return 200, admin-only mutations return 403
    Project archProject = projectRepo.findByCodePrefix("ARCH1").orElseThrow();
    projectMemberRepo.saveAndFlush(ProjectMember.builder()
        .project(archProject)
        .user(secondUser)
        .role(ProjectRole.member)
        .build());

    mockMvc.perform(get("/api/projects/ARCH1")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + secondToken))
        .andExpect(status().isOk());

    mockMvc.perform(get("/api/projects/ARCH1/statuses")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + secondToken))
        .andExpect(status().isOk());

    mockMvc.perform(patch("/api/projects/ARCH1")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + secondToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(
                new UpdateProjectRequest("Member Edit", "Denied", ProjectStatus.on_going))))
        .andExpect(status().isForbidden());

    mockMvc.perform(delete("/api/projects/ARCH1")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + secondToken))
        .andExpect(status().isForbidden());

    mockMvc.perform(post("/api/projects/ARCH1/statuses")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + secondToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new CreateTicketStatusRequest("QA", "#9333EA", false))))
        .andExpect(status().isForbidden());
  }

  @Test
  void memberRoleTransferLeaveAndMaintainerPermissions_followBusinessRules() throws Exception {
    User admin = authRepo.saveAndFlush(User.builder()
        .username("owner_admin")
        .email("owner_admin@example.com")
        .firstName("Owner")
        .lastName("Admin")
        .password("hashed-password")
        .build());
    User teammate = authRepo.saveAndFlush(User.builder()
        .username("team_member")
        .email("team_member@example.com")
        .firstName("Team")
        .lastName("Member")
        .password("hashed-password")
        .build());

    String adminToken = jwtUtil.generateAccessToken(UserPrincipal.builder()
        .id(admin.getId())
        .username(admin.getUsername())
        .email(admin.getEmail())
        .build());
    String teammateToken = jwtUtil.generateAccessToken(UserPrincipal.builder()
        .id(teammate.getId())
        .username(teammate.getUsername())
        .email(teammate.getEmail())
        .build());

    mockMvc.perform(post("/api/projects")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(
                new NewProjectRequest("Ownership Project", "OWN1", "RBAC flow"))))
        .andExpect(status().isCreated());

    Project project = projectRepo.findByCodePrefix("OWN1").orElseThrow();
    projectMemberRepo.saveAndFlush(ProjectMember.builder()
        .project(project)
        .user(teammate)
        .role(ProjectRole.member)
        .build());

    // Admin list exposes userId for role/transfer actions
    mockMvc.perform(get("/api/projects/OWN1/members")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data[0].userId").exists());

    // Admin promotes member -> maintainer; cannot assign admin via role endpoint
    mockMvc.perform(patch("/api/projects/OWN1/members/" + teammate.getId() + "/role")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UpdateMemberRoleRequest(ProjectRole.maintainer))))
        .andExpect(status().isOk());

    mockMvc.perform(patch("/api/projects/OWN1/members/" + teammate.getId() + "/role")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UpdateMemberRoleRequest(ProjectRole.admin))))
        .andExpect(status().isBadRequest());

    // Maintainer cannot change roles, archive, or modify workflow stages, but CAN update project metadata
    mockMvc.perform(patch("/api/projects/OWN1/members/" + admin.getId() + "/role")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + teammateToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UpdateMemberRoleRequest(ProjectRole.member))))
        .andExpect(status().isForbidden());

    mockMvc.perform(patch("/api/projects/OWN1")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + teammateToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(
                new UpdateProjectRequest("Maintainer Updated", "New info", ProjectStatus.on_hold))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.name").value("Maintainer Updated"))
        .andExpect(jsonPath("$.data.status").value("on_hold"));

    mockMvc.perform(delete("/api/projects/OWN1")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + teammateToken))
        .andExpect(status().isForbidden());

    mockMvc.perform(post("/api/projects/OWN1/statuses")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + teammateToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new CreateTicketStatusRequest("QA", "#9333EA", false))))
        .andExpect(status().isForbidden());

    // Admin cannot leave before transferring ownership
    mockMvc.perform(post("/api/projects/OWN1/leave")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
        .andExpect(status().isBadRequest());

    // Archive project -> role changes blocked, but ownership transfer & leave remain allowed
    mockMvc.perform(delete("/api/projects/OWN1")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
        .andExpect(status().isOk());

    mockMvc.perform(patch("/api/projects/OWN1/members/" + teammate.getId() + "/role")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UpdateMemberRoleRequest(ProjectRole.member))))
        .andExpect(status().isForbidden());

    mockMvc.perform(post("/api/projects/OWN1/transfer")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new TransferAdminRequest(teammate.getId()))))
        .andExpect(status().isOk());

    entityManager.flush();
    entityManager.clear();

    Project reloaded = projectRepo.findByCodePrefix("OWN1").orElseThrow();
    assertEquals(teammate.getId(), reloaded.getCreator().getId());
    assertEquals(
        ProjectRole.admin,
        projectMemberRepo.findByProjectIdAndUserId(reloaded.getId(), teammate.getId()).orElseThrow().getRole());
    assertEquals(
        ProjectRole.member,
        projectMemberRepo.findByProjectIdAndUserId(reloaded.getId(), admin.getId()).orElseThrow().getRole());

    // Previous admin (now member) can leave even while project is archived
    mockMvc.perform(post("/api/projects/OWN1/leave")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
        .andExpect(status().isOk());

    mockMvc.perform(get("/api/projects/OWN1")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
        .andExpect(status().isForbidden());

    // New admin can unarchive the project
    mockMvc.perform(post("/api/projects/OWN1/unarchive")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + teammateToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("on_going"));
  }

  @Test
  void kickMember_enforcesRoleHierarchyAndArchivedGuard() throws Exception {
    User admin = authRepo.saveAndFlush(User.builder()
        .username("kick_admin")
        .email("kick_admin@example.com")
        .firstName("Kick")
        .lastName("Admin")
        .password("hashed-password")
        .build());
    User maintainerA = authRepo.saveAndFlush(User.builder()
        .username("kick_maint_a")
        .email("kick_maint_a@example.com")
        .firstName("Maint")
        .lastName("Alpha")
        .password("hashed-password")
        .build());
    User maintainerB = authRepo.saveAndFlush(User.builder()
        .username("kick_maint_b")
        .email("kick_maint_b@example.com")
        .firstName("Maint")
        .lastName("Beta")
        .password("hashed-password")
        .build());
    User regularMember = authRepo.saveAndFlush(User.builder()
        .username("kick_member")
        .email("kick_member@example.com")
        .firstName("Regular")
        .lastName("Member")
        .password("hashed-password")
        .build());

    String adminToken = jwtUtil.generateAccessToken(UserPrincipal.builder()
        .id(admin.getId())
        .username(admin.getUsername())
        .email(admin.getEmail())
        .build());
    String maintAToken = jwtUtil.generateAccessToken(UserPrincipal.builder()
        .id(maintainerA.getId())
        .username(maintainerA.getUsername())
        .email(maintainerA.getEmail())
        .build());
    String memberToken = jwtUtil.generateAccessToken(UserPrincipal.builder()
        .id(regularMember.getId())
        .username(regularMember.getUsername())
        .email(regularMember.getEmail())
        .build());

    mockMvc.perform(post("/api/projects")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(
                new NewProjectRequest("Kick Project", "KCK1", "Kick RBAC flow"))))
        .andExpect(status().isCreated());

    Project project = projectRepo.findByCodePrefix("KCK1").orElseThrow();
    projectMemberRepo.saveAndFlush(ProjectMember.builder()
        .project(project)
        .user(maintainerA)
        .role(ProjectRole.maintainer)
        .build());
    projectMemberRepo.saveAndFlush(ProjectMember.builder()
        .project(project)
        .user(maintainerB)
        .role(ProjectRole.maintainer)
        .build());
    projectMemberRepo.saveAndFlush(ProjectMember.builder()
        .project(project)
        .user(regularMember)
        .role(ProjectRole.member)
        .build());

    // Member cannot kick anyone
    mockMvc.perform(post("/api/projects/KCK1/members/kick")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new KickMemberRequest(maintainerB.getId()))))
        .andExpect(status().isForbidden());

    // Maintainer cannot kick admin or another maintainer
    mockMvc.perform(post("/api/projects/KCK1/members/kick")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + maintAToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new KickMemberRequest(admin.getId()))))
        .andExpect(status().isForbidden());

    mockMvc.perform(post("/api/projects/KCK1/members/kick")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + maintAToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new KickMemberRequest(maintainerB.getId()))))
        .andExpect(status().isForbidden());

    // Maintainer can kick regular member -> kicked user loses project access
    mockMvc.perform(post("/api/projects/KCK1/members/kick")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + maintAToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new KickMemberRequest(regularMember.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));

    mockMvc.perform(get("/api/projects/KCK1")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
        .andExpect(status().isForbidden());

    // Admin can kick maintainer
    mockMvc.perform(post("/api/projects/KCK1/members/kick")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new KickMemberRequest(maintainerB.getId()))))
        .andExpect(status().isOk());

    // Archived project blocks kick
    mockMvc.perform(delete("/api/projects/KCK1")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
        .andExpect(status().isOk());

    mockMvc.perform(post("/api/projects/KCK1/members/kick")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new KickMemberRequest(maintainerA.getId()))))
        .andExpect(status().isForbidden());
  }
}

