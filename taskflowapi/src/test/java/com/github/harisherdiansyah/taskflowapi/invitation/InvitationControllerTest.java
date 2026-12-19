package com.github.harisherdiansyah.taskflowapi.invitation;

import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;
import com.github.harisherdiansyah.taskflowapi.common.exception.GlobalExceptionHandler;
import com.github.harisherdiansyah.taskflowapi.invitation.dto.AcceptInvitationResponse;
import com.github.harisherdiansyah.taskflowapi.invitation.dto.InvitationInfoResponse;

@ExtendWith(MockitoExtension.class)
class InvitationControllerTest {

  @Mock
  private InvitationService invitationService;

  private MockMvc mockMvc;
  private UUID userId;

  @BeforeEach
  void setUp() {
    InvitationController controller = new InvitationController(invitationService);
    mockMvc = MockMvcBuilders.standaloneSetup(controller)
        .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
        .setControllerAdvice(new GlobalExceptionHandler())
        .build();

    userId = UUID.randomUUID();
    UserPrincipal principal = UserPrincipal.builder()
        .id(userId)
        .username("invitee")
        .email("invitee@example.com")
        .build();
    SecurityContextHolder.getContext().setAuthentication(
        new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
  }

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void tokenInvitationEndpoints_returnExpectedResponses() throws Exception {
    when(invitationService.getInvitationInfo("tok-123")).thenReturn(
        new InvitationInfoResponse("Taskflow Core", "Haris Dev", "member", "invitee@example.com", "tok-123", "Active"));
    when(invitationService.acceptInvitation("tok-123", userId, "invitee@example.com"))
        .thenReturn(new AcceptInvitationResponse("TFC"));
    doNothing().when(invitationService).declineInvitation("tok-123", "invitee@example.com");

    mockMvc.perform(get("/api/invitations/tok-123"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.projectName").value("Taskflow Core"))
        .andExpect(jsonPath("$.data.inviterName").value("Haris Dev"))
        .andExpect(jsonPath("$.data.role").value("member"))
        .andExpect(jsonPath("$.data.status").value("Active"));

    mockMvc.perform(post("/api/invitations/tok-123/accept"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.codePrefix").value("TFC"));

    mockMvc.perform(post("/api/invitations/tok-123/decline"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));

    verify(invitationService).acceptInvitation("tok-123", userId, "invitee@example.com");
    verify(invitationService).declineInvitation("tok-123", "invitee@example.com");
  }
}
