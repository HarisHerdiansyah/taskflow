package com.github.harisherdiansyah.taskflowapi.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ConflictException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DuplicateResourceException;
import com.github.harisherdiansyah.taskflowapi.project.dto.SprintRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.SprintResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.TicketRepository;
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
class SprintServiceTest {

  @Mock
  private ProjectRepository projectRepo;

  @Mock
  private SprintRepository sprintRepo;

  @Mock
  private TicketRepository ticketRepo;

  private SprintService service;
  private UUID projectId;
  private Project project;
  private OffsetDateTime start;
  private OffsetDateTime end;

  @BeforeEach
  void setUp() {
    service = new SprintService(projectRepo, sprintRepo, ticketRepo);
    projectId = UUID.randomUUID();
    project = Project.builder()
      .id(projectId)
      .codePrefix("TF")
      .name("Taskflow")
      .status(ProjectStatus.on_going)
      .build();
    start = OffsetDateTime.of(2026, 12, 1, 0, 0, 0, 0, ZoneOffset.UTC);
    end = OffsetDateTime.of(2026, 12, 15, 0, 0, 0, 0, ZoneOffset.UTC);
  }

  @Test
  void getSprints_returnsMappedResponses() {
    Sprint sprint = Sprint.builder()
      .id(UUID.randomUUID())
      .project(project)
      .title("Sprint 1")
      .description("Initial delivery")
      .status(SprintStatus.active)
      .startDate(start)
      .endDate(end)
      .build();

    when(projectRepo.findByCodePrefix("TF")).thenReturn(Optional.of(project));
    when(sprintRepo.findAllByProjectIdOrderByStartDateDesc(projectId))
      .thenReturn(List.of(sprint));

    List<SprintResponse> result = service.getSprints("TF");

    assertEquals(1, result.size());
    assertEquals("Sprint 1", result.getFirst().title());
    assertEquals(SprintStatus.active, result.getFirst().status());
  }

  @Test
  void createSprint_trimsFieldsAndValidatesDateUniqueAndSingleActive() {
    when(projectRepo.findByCodePrefix("TF")).thenReturn(Optional.of(project));

    // Invalid date range
    assertThrows(BadRequestException.class, () ->
      service.createSprint(
        "TF",
        new SprintRequest("Sprint 1", "Goal", end, start, SprintStatus.planned)
      )
    );

    // Duplicate title
    when(sprintRepo.existsByProjectIdAndTitleIgnoreCase(projectId, "Sprint 1"))
      .thenReturn(true);
    assertThrows(DuplicateResourceException.class, () ->
      service.createSprint(
        "TF",
        new SprintRequest("  Sprint 1  ", null, start, end, SprintStatus.planned)
      )
    );

    // Conflict when another active sprint exists
    when(sprintRepo.existsByProjectIdAndTitleIgnoreCase(projectId, "Sprint 2"))
      .thenReturn(false);
    when(sprintRepo.existsByProjectIdAndStatus(projectId, SprintStatus.active))
      .thenReturn(true);
    assertThrows(ConflictException.class, () ->
      service.createSprint(
        "TF",
        new SprintRequest("Sprint 2", "", start, end, SprintStatus.active)
      )
    );
    verify(sprintRepo, never()).saveAndFlush(any());

    // Valid planned sprint succeeds
    when(sprintRepo.saveAndFlush(any(Sprint.class))).thenAnswer(inv -> {
      Sprint s = inv.getArgument(0);
      s.setId(UUID.randomUUID());
      return s;
    });

    SprintResponse created = service.createSprint(
      "TF",
      new SprintRequest(
        "  Sprint 2  ",
        "  Next milestone  ",
        start,
        end,
        SprintStatus.planned
      )
    );

    assertEquals("Sprint 2", created.title());
    assertEquals("Next milestone", created.description());
    assertEquals(SprintStatus.planned, created.status());
  }

  @Test
  void updateSprint_updatesFieldsAndRejectsSecondActiveSprint() {
    UUID sprintId = UUID.randomUUID();
    Sprint existing = Sprint.builder()
      .id(sprintId)
      .project(project)
      .title("Sprint 1")
      .description("Old")
      .status(SprintStatus.planned)
      .startDate(start)
      .endDate(end)
      .build();

    when(projectRepo.findByCodePrefix("TF")).thenReturn(Optional.of(project));
    when(sprintRepo.findByIdAndProjectId(sprintId, projectId)).thenReturn(
      Optional.of(existing)
    );
    when(
      sprintRepo.existsByProjectIdAndTitleIgnoreCaseAndIdNot(
        projectId,
        "Sprint 1 Updated",
        sprintId
      )
    ).thenReturn(false);
    when(
      sprintRepo.existsByProjectIdAndStatusAndIdNot(
        projectId,
        SprintStatus.active,
        sprintId
      )
    ).thenReturn(true);

    assertThrows(ConflictException.class, () ->
      service.updateSprint(
        "TF",
        sprintId,
        new SprintRequest(
          "Sprint 1 Updated",
          "New",
          start,
          end,
          SprintStatus.active
        )
      )
    );

    when(
      sprintRepo.existsByProjectIdAndStatusAndIdNot(
        projectId,
        SprintStatus.active,
        sprintId
      )
    ).thenReturn(false);
    when(sprintRepo.saveAndFlush(any(Sprint.class))).thenAnswer(inv ->
      inv.getArgument(0)
    );

    SprintResponse updated = service.updateSprint(
      "TF",
      sprintId,
      new SprintRequest(
        "  Sprint 1 Updated  ",
        null,
        start,
        end.plusDays(7),
        SprintStatus.active
      )
    );

    assertEquals("Sprint 1 Updated", updated.title());
    assertEquals("", updated.description());
    assertEquals(SprintStatus.active, updated.status());
    assertEquals(end.plusDays(7), updated.endDate());
  }

  @Test
  void deleteSprint_deletesWhenFoundAndThrowsWhenMissing() {
    UUID sprintId = UUID.randomUUID();
    Sprint existing = Sprint.builder()
      .id(sprintId)
      .project(project)
      .title("Sprint 1")
      .status(SprintStatus.planned)
      .startDate(start)
      .endDate(end)
      .build();

    when(projectRepo.findByCodePrefix("TF")).thenReturn(Optional.of(project));
    when(sprintRepo.findByIdAndProjectId(sprintId, projectId)).thenReturn(
      Optional.of(existing)
    );

    service.deleteSprint("TF", sprintId);

    verify(ticketRepo).clearSprintFromTickets(sprintId);
    verify(sprintRepo).deleteById(sprintId);
    verify(sprintRepo).flush();

    UUID missingId = UUID.randomUUID();
    when(sprintRepo.findByIdAndProjectId(missingId, projectId)).thenReturn(
      Optional.empty()
    );
    assertThrows(DataNotFoundException.class, () ->
      service.deleteSprint("TF", missingId)
    );
  }
}
