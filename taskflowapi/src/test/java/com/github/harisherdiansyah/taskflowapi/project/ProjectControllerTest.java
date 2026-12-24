package com.github.harisherdiansyah.taskflowapi.project;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;
import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.GlobalExceptionHandler;
import com.github.harisherdiansyah.taskflowapi.project.dto.KickMemberRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.NewProjectRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.ProjectAggregateResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.ProjectInfoResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.ProjectMemberResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.TransferAdminRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.UpdateMemberRoleRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.UpdateProjectRequest;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class ProjectControllerTest {

  @Mock
  private ProjectService projectService;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = JsonMapper.builder().build();
  private UUID userId;

  @BeforeEach
  void setUp() {
    ProjectController controller = new ProjectController(projectService);
    mockMvc = MockMvcBuilders.standaloneSetup(controller)
        .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
        .setControllerAdvice(new GlobalExceptionHandler())
        .build();

    userId = UUID.randomUUID();
    UserPrincipal principal = UserPrincipal.builder()
        .id(userId)
        .username("harisdev")
        .email("haris@example.com")
        .build();
    SecurityContextHolder.getContext().setAuthentication(
        new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
  }

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void createProject_returnsCreatedWhenValidAndBadRequestWhenInvalid() throws Exception {
    NewProjectRequest valid = new NewProjectRequest("Taskflow Core", "TFC", "Core backend project");
    doNothing().when(projectService).createProject(any(NewProjectRequest.class), eq(userId));

    mockMvc.perform(post("/api/projects")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(valid)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.status").value(201));

    NewProjectRequest invalid = new NewProjectRequest("", "", "");
    mockMvc.perform(post("/api/projects")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(invalid)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.name").exists())
        .andExpect(jsonPath("$.errors.codePrefix").exists())
        .andExpect(jsonPath("$.errors.description").exists());
  }

  @Test
  void getProjectInfo_returnsProjectInfoAndNotFoundWhenMissing() throws Exception {
    when(projectService.getProjectInfo("TFC"))
        .thenReturn(new ProjectInfoResponse("Taskflow Core", "Core backend", ProjectStatus.on_going));
    when(projectService.getProjectInfo("MISSING"))
        .thenThrow(new DataNotFoundException("Project (MISSING) not found."));

    mockMvc.perform(get("/api/projects/TFC"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.name").value("Taskflow Core"))
        .andExpect(jsonPath("$.data.status").value("on_going"));

    mockMvc.perform(get("/api/projects/MISSING"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.status").value(404));
  }

  @Test
  void getProjectMembers_returnsMembersList() throws Exception {
    UUID memberUserId = UUID.randomUUID();
    when(projectService.getProjectMembers("TFC")).thenReturn(List.of(
        new ProjectMemberResponse(
            memberUserId,
            "Haris Herdiansyah",
            "haris@example.com",
            ProjectRole.admin,
            OffsetDateTime.now())));

    mockMvc.perform(get("/api/projects/TFC/members"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data[0].userId").value(memberUserId.toString()))
        .andExpect(jsonPath("$.data[0].userName").value("Haris Herdiansyah"))
        .andExpect(jsonPath("$.data[0].email").value("haris@example.com"))
        .andExpect(jsonPath("$.data[0].role").value("admin"));
  }

  @Test
  void getProjectList_returnsAggregatedProjectsForAuthenticatedUser() throws Exception {
    when(projectService.getProjectList(userId)).thenReturn(List.of(
        new ProjectAggregateResponse("Taskflow Core", "TFC", "Core backend", ProjectStatus.on_going, 4L, 2L)));

    mockMvc.perform(get("/api/projects"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data[0].projectName").value("Taskflow Core"))
        .andExpect(jsonPath("$.data[0].codePrefix").value("TFC"))
        .andExpect(jsonPath("$.data[0].description").value("Core backend"))
        .andExpect(jsonPath("$.data[0].projectStatus").value("on_going"))
        .andExpect(jsonPath("$.data[0].totalTicket").value(4))
        .andExpect(jsonPath("$.data[0].totalMember").value(2));
  }

  @Test
  void updateArchiveAndUnarchiveProject_endpointsWorkAndValidate() throws Exception {
    UpdateProjectRequest validUpdate = new UpdateProjectRequest("Updated Name", "Updated Desc", ProjectStatus.done);
    when(projectService.updateProject(eq("TFC"), any(UpdateProjectRequest.class)))
        .thenReturn(new ProjectInfoResponse("Updated Name", "Updated Desc", ProjectStatus.done));
    doNothing().when(projectService).archiveProject("TFC");
    when(projectService.unarchiveProject("TFC"))
        .thenReturn(new ProjectInfoResponse("Updated Name", "Updated Desc", ProjectStatus.on_going));

    mockMvc.perform(patch("/api/projects/TFC")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(validUpdate)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.name").value("Updated Name"))
        .andExpect(jsonPath("$.data.status").value("done"));

    UpdateProjectRequest invalidUpdate = new UpdateProjectRequest("", "", null);
    mockMvc.perform(patch("/api/projects/TFC")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(invalidUpdate)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.name").exists())
        .andExpect(jsonPath("$.errors.description").exists())
        .andExpect(jsonPath("$.errors.status").exists());

    mockMvc.perform(delete("/api/projects/TFC"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));

    mockMvc.perform(post("/api/projects/TFC/unarchive"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("on_going"));
  }

  @Test
  void memberRoleTransferAndLeaveEndpoints_validateAndDelegate() throws Exception {
    UUID targetUserId = UUID.randomUUID();
    doNothing().when(projectService).leaveProject("TFC", userId);
    doNothing().when(projectService).transferAdmin("TFC", userId, targetUserId);
    doNothing().when(projectService).updateMemberRole("TFC", userId, targetUserId, ProjectRole.maintainer);

    mockMvc.perform(post("/api/projects/TFC/leave"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));

    mockMvc.perform(post("/api/projects/TFC/transfer")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new TransferAdminRequest(targetUserId))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));

    mockMvc.perform(post("/api/projects/TFC/transfer")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new TransferAdminRequest(null))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.targetUserId").exists());

    mockMvc.perform(post("/api/projects/TFC/members/change-role")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UpdateMemberRoleRequest(targetUserId, ProjectRole.maintainer))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));

    mockMvc.perform(post("/api/projects/TFC/members/change-role")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UpdateMemberRoleRequest(null, null))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.userId").exists())
        .andExpect(jsonPath("$.errors.role").exists());

    verify(projectService).leaveProject("TFC", userId);
    verify(projectService).transferAdmin("TFC", userId, targetUserId);
    verify(projectService).updateMemberRole("TFC", userId, targetUserId, ProjectRole.maintainer);
  }

  @Test
  void kickProjectMember_validatesPayloadAndDelegates() throws Exception {
    UUID targetUserId = UUID.randomUUID();
    doNothing().when(projectService).kickMember("TFC", userId, targetUserId);

    mockMvc.perform(post("/api/projects/TFC/members/kick")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new KickMemberRequest(targetUserId))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));

    mockMvc.perform(post("/api/projects/TFC/members/kick")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new KickMemberRequest(null))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.userId").exists());

    verify(projectService).kickMember("TFC", userId, targetUserId);
  }
}

