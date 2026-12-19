package com.github.harisherdiansyah.taskflowapi.invitation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

import com.github.harisherdiansyah.taskflowapi.auth.AuthenticationRepository;
import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;
import com.github.harisherdiansyah.taskflowapi.common.util.JwtUtil;
import com.github.harisherdiansyah.taskflowapi.invitation.dto.CreateInvitationRequest;
import com.github.harisherdiansyah.taskflowapi.project.Project;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMember;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMemberRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRole;
import com.github.harisherdiansyah.taskflowapi.project.dto.NewProjectRequest;
import com.github.harisherdiansyah.taskflowapi.user.User;
import com.jayway.jsonpath.JsonPath;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@Transactional
class InvitationIntegrationTest {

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
  private InvitationRepository invitationRepo;

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.webAppContextSetup(context)
        .apply(springSecurity())
        .build();
  }

  @Test
  void invitationLifecycle_enforcesRolesArchiveStateAndCrudFlow() throws Exception {
    User admin = authRepo.saveAndFlush(User.builder()
        .username("inv_admin")
        .email("inv_admin@example.com")
        .firstName("Inv")
        .lastName("Admin")
        .password("hashed-password")
        .build());
    User member = authRepo.saveAndFlush(User.builder()
        .username("inv_member")
        .email("inv_member@example.com")
        .firstName("Inv")
        .lastName("Member")
        .password("hashed-password")
        .build());

    String adminToken = jwtUtil.generateAccessToken(UserPrincipal.builder()
        .id(admin.getId())
        .username(admin.getUsername())
        .email(admin.getEmail())
        .build());
    String memberToken = jwtUtil.generateAccessToken(UserPrincipal.builder()
        .id(member.getId())
        .username(member.getUsername())
        .email(member.getEmail())
        .build());

    mockMvc.perform(post("/api/projects")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(
                new NewProjectRequest("Invite Project", "INV1", "Invite flow"))))
        .andExpect(status().isCreated());

    Project project = projectRepo.findByCodePrefix("INV1").orElseThrow();
    projectMemberRepo.saveAndFlush(ProjectMember.builder()
        .project(project)
        .user(member)
        .role(ProjectRole.member)
        .build());

    // Plain member cannot list or create invitations
    mockMvc.perform(get("/api/projects/INV1/invitations")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
        .andExpect(status().isForbidden());

    mockMvc.perform(post("/api/projects/INV1/invitations")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new CreateInvitationRequest("invitee@example.com"))))
        .andExpect(status().isForbidden());

    // Admin creates and lists invitation
    mockMvc.perform(post("/api/projects/INV1/invitations")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new CreateInvitationRequest("invitee@example.com"))))
        .andExpect(status().isCreated());

    String listBody = mockMvc.perform(get("/api/projects/INV1/invitations")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.length()").value(1))
        .andExpect(jsonPath("$.data[0].email").value("invitee@example.com"))
        .andExpect(jsonPath("$.data[0].invitedBy").value("inv_admin"))
        .andExpect(jsonPath("$.data[0].status").value("Active"))
        .andReturn()
        .getResponse()
        .getContentAsString();

    String invitationId = JsonPath.read(listBody, "$.data[0].id");

    // Plain member cannot cancel invitation
    mockMvc.perform(delete("/api/projects/INV1/invitations/" + invitationId)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
        .andExpect(status().isForbidden());

    // Admin cancels invitation and list becomes empty
    mockMvc.perform(delete("/api/projects/INV1/invitations/" + invitationId)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));

    mockMvc.perform(get("/api/projects/INV1/invitations")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.length()").value(0));

    // Verify computed invitation statuses: Declined takes precedence over Expired
    OffsetDateTime expiredAt = OffsetDateTime.now(ZoneOffset.UTC).minusDays(1);
    invitationRepo.saveAndFlush(ProjectInvitation.builder()
        .project(project)
        .email("declined-expired@example.com")
        .invitationToken("declined-expired-token-123")
        .invitedBy(admin)
        .status(InvitationStatus.declined)
        .expiresAt(expiredAt)
        .build());
    invitationRepo.saveAndFlush(ProjectInvitation.builder()
        .project(project)
        .email("pending-expired@example.com")
        .invitationToken("pending-expired-token-123")
        .invitedBy(admin)
        .status(InvitationStatus.pending)
        .expiresAt(expiredAt)
        .build());

    String statusListBody = mockMvc.perform(get("/api/projects/INV1/invitations")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.length()").value(2))
        .andReturn()
        .getResponse()
        .getContentAsString();

    List<String> declinedMatches = JsonPath.read(
        statusListBody, "$.data[?(@.email == 'declined-expired@example.com')].status");
    List<String> expiredMatches = JsonPath.read(
        statusListBody, "$.data[?(@.email == 'pending-expired@example.com')].status");
    assertEquals(List.of("Declined"), declinedMatches);
    assertEquals(List.of("Expired"), expiredMatches);

    // Deleting again returns 404
    mockMvc.perform(delete("/api/projects/INV1/invitations/" + invitationId)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
        .andExpect(status().isNotFound());

    // Archived project blocks invitation creation but keeps list readable
    mockMvc.perform(delete("/api/projects/INV1")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
        .andExpect(status().isOk());

    mockMvc.perform(post("/api/projects/INV1/invitations")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new CreateInvitationRequest("blocked@example.com"))))
        .andExpect(status().isForbidden());

    mockMvc.perform(get("/api/projects/INV1/invitations")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
        .andExpect(status().isOk());
  }
}
