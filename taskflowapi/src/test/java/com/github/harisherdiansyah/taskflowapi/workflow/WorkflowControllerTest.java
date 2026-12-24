package com.github.harisherdiansyah.taskflowapi.workflow;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import com.github.harisherdiansyah.taskflowapi.workflow.dto.CreateTicketStatusRequest;
import com.github.harisherdiansyah.taskflowapi.workflow.dto.ReorderTicketStatusesRequest;
import com.github.harisherdiansyah.taskflowapi.workflow.dto.TicketStatusResponse;
import com.github.harisherdiansyah.taskflowapi.workflow.dto.UpdateTicketStatusRequest;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class WorkflowControllerTest {

  @Mock
  private WorkflowService workflowService;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = JsonMapper.builder().build();
  private UUID userId;

  @BeforeEach
  void setUp() {
    WorkflowController controller = new WorkflowController(workflowService);
    mockMvc = MockMvcBuilders.standaloneSetup(controller)
        .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
        .setControllerAdvice(new GlobalExceptionHandler())
        .build();

    userId = UUID.randomUUID();
    UserPrincipal principal = UserPrincipal.builder()
        .id(userId)
        .username("harisdev")
        .email("haris@example.com")
        .isVerified(true)
        .build();
    SecurityContextHolder.getContext().setAuthentication(
        new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
  }

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void statusEndpoints_supportListCreateUpdateReorderAndDelete() throws Exception {
    UUID id1 = UUID.randomUUID();
    UUID id2 = UUID.randomUUID();
    TicketStatusResponse status1 = new TicketStatusResponse(id1, "TODO", 0, false, "#64748B", 2L);
    TicketStatusResponse status2 = new TicketStatusResponse(id2, "IN REVIEW", 1, false, "#F59E0B", 0L);

    when(workflowService.getStatuses("TF")).thenReturn(List.of(status1));
    when(workflowService.createStatus(eq("TF"), any(CreateTicketStatusRequest.class)))
        .thenReturn(status2);
    when(workflowService.updateStatus(eq("TF"), eq(id2), any(UpdateTicketStatusRequest.class)))
        .thenReturn(new TicketStatusResponse(id2, "QA", 1, false, "#9333EA", 0L));
    when(workflowService.reorderStatuses(eq("TF"), any(ReorderTicketStatusesRequest.class)))
        .thenReturn(List.of(status2, status1));
    doNothing().when(workflowService).deleteStatus("TF", id1, id2);

    mockMvc.perform(get("/api/workflows/TF"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data[0].colorHex").value("#64748B"));

    mockMvc.perform(post("/api/workflows/TF")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new CreateTicketStatusRequest("IN REVIEW", "#F59E0B", false))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.data.name").value("IN REVIEW"));

    mockMvc.perform(patch("/api/workflows/TF/" + id2)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UpdateTicketStatusRequest("QA", "#9333EA", false))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.colorHex").value("#9333EA"));

    mockMvc.perform(put("/api/workflows/TF/reorder")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new ReorderTicketStatusesRequest(List.of(id2, id1)))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data[0].name").value("IN REVIEW"));

    mockMvc.perform(delete("/api/workflows/TF/" + id1).param("targetStatusId", id2.toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));
  }

  @Test
  void createTicketStatus_rejectsInvalidHexColor() throws Exception {
    mockMvc.perform(post("/api/workflows/TF")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new CreateTicketStatusRequest("QA", "red", false))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.colorHex").exists());
  }
}
