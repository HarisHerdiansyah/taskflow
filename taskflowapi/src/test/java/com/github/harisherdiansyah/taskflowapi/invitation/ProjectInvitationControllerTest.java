package com.github.harisherdiansyah.taskflowapi.invitation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import com.github.harisherdiansyah.taskflowapi.common.exception.GlobalExceptionHandler;
import com.github.harisherdiansyah.taskflowapi.invitation.dto.CreateInvitationRequest;
import com.github.harisherdiansyah.taskflowapi.invitation.dto.InvitationResponse;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class ProjectInvitationControllerTest {

  @Mock
  private InvitationService invitationService;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = JsonMapper.builder().build();
  private UUID userId;

  @BeforeEach
  void setUp() {
    ProjectInvitationController controller = new ProjectInvitationController(invitationService);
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
  void invitationEndpoints_returnExpectedStatuses() throws Exception {
    UUID invitationId = UUID.randomUUID();
    UUID projectId = UUID.randomUUID();
    when(invitationService.getInvitationList("TFC")).thenReturn(List.of(
        new InvitationResponse(invitationId, projectId, "invitee@example.com", "haris", "Active")));
    doNothing().when(invitationService)
        .createInvitation(any(CreateInvitationRequest.class), eq("TFC"), eq(userId));
    doNothing().when(invitationService).deleteInvitation("TFC", invitationId);

    mockMvc.perform(get("/api/projects/TFC/invitations"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data[0].id").value(invitationId.toString()))
        .andExpect(jsonPath("$.data[0].status").value("Active"));

    mockMvc.perform(post("/api/projects/TFC/invitations")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new CreateInvitationRequest("invitee@example.com"))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.success").value(true));

    mockMvc.perform(delete("/api/projects/TFC/invitations/" + invitationId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));

    verify(invitationService).deleteInvitation("TFC", invitationId);
  }
}
