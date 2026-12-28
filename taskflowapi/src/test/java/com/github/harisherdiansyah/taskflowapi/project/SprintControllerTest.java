package com.github.harisherdiansyah.taskflowapi.project;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.github.harisherdiansyah.taskflowapi.common.exception.GlobalExceptionHandler;
import com.github.harisherdiansyah.taskflowapi.project.dto.SprintRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.SprintResponse;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class SprintControllerTest {

  @Mock
  private SprintService sprintService;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = JsonMapper.builder().build();

  @BeforeEach
  void setUp() {
    SprintController controller = new SprintController(sprintService);
    mockMvc = MockMvcBuilders.standaloneSetup(controller)
      .setControllerAdvice(new GlobalExceptionHandler())
      .build();
  }

  @Test
  void sprintEndpoints_supportListCreateUpdateAndDelete() throws Exception {
    UUID projectId = UUID.randomUUID();
    UUID sprintId = UUID.randomUUID();
    OffsetDateTime start = OffsetDateTime.of(
      2026,
      12,
      1,
      0,
      0,
      0,
      0,
      ZoneOffset.UTC
    );
    OffsetDateTime end = OffsetDateTime.of(
      2026,
      12,
      15,
      0,
      0,
      0,
      0,
      ZoneOffset.UTC
    );

    SprintResponse sprint = new SprintResponse(
      sprintId,
      projectId,
      "Sprint 1",
      "MVP Scope",
      SprintStatus.active,
      start,
      end
    );
    SprintResponse updatedSprint = new SprintResponse(
      sprintId,
      projectId,
      "Sprint 1 Revised",
      "Updated Goal",
      SprintStatus.completed,
      start,
      end
    );

    when(sprintService.getSprints("TF")).thenReturn(List.of(sprint));
    when(sprintService.createSprint(eq("TF"), any(SprintRequest.class)))
      .thenReturn(sprint);
    when(
      sprintService.updateSprint(
        eq("TF"),
        eq(sprintId),
        any(SprintRequest.class)
      )
    ).thenReturn(updatedSprint);
    doNothing().when(sprintService).deleteSprint("TF", sprintId);

    mockMvc
      .perform(get("/api/projects/TF/sprints"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.data[0].title").value("Sprint 1"))
      .andExpect(jsonPath("$.data[0].status").value("active"));

    mockMvc
      .perform(
        post("/api/projects/TF/sprints")
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new SprintRequest(
                "Sprint 1",
                "MVP Scope",
                start,
                end,
                SprintStatus.active
              )
            )
          )
      )
      .andExpect(status().isCreated())
      .andExpect(jsonPath("$.data.title").value("Sprint 1"));

    mockMvc
      .perform(
        put("/api/projects/TF/sprints/" + sprintId)
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            objectMapper.writeValueAsString(
              new SprintRequest(
                "Sprint 1 Revised",
                "Updated Goal",
                start,
                end,
                SprintStatus.completed
              )
            )
          )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.data.status").value("completed"));

    mockMvc
      .perform(delete("/api/projects/TF/sprints/" + sprintId))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.success").value(true));
  }

  @Test
  void createSprint_rejectsBlankTitleAndMissingRequiredFields()
    throws Exception {
    mockMvc
      .perform(
        post("/api/projects/TF/sprints")
          .contentType(MediaType.APPLICATION_JSON)
          .content("{\"title\":\"   \"}")
      )
      .andExpect(status().isBadRequest())
      .andExpect(jsonPath("$.errors.title").exists())
      .andExpect(jsonPath("$.errors.startDate").exists())
      .andExpect(jsonPath("$.errors.endDate").exists())
      .andExpect(jsonPath("$.errors.status").exists());
  }
}
