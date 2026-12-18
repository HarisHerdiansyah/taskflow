package com.github.harisherdiansyah.taskflowapi.ticket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DuplicateResourceException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import com.github.harisherdiansyah.taskflowapi.project.Project;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMember;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMemberRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRole;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.CreateTicketStatusRequest;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.ReorderTicketStatusesRequest;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.TicketStatusResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.UpdateTicketStatusRequest;

@ExtendWith(MockitoExtension.class)
class TicketStatusServiceTest {

  @Mock
  private ProjectRepository projectRepo;
  @Mock
  private ProjectMemberRepository projectMemberRepo;
  @Mock
  private TicketStatusRepository ticketStatusRepo;
  @Mock
  private TicketRepository ticketRepo;

  private TicketStatusService service;
  private UUID projectId;
  private UUID userId;
  private Project project;
  private ProjectMember adminMember;

  @BeforeEach
  void setUp() {
    service = new TicketStatusService(projectRepo, projectMemberRepo, ticketStatusRepo, ticketRepo);
    projectId = UUID.randomUUID();
    userId = UUID.randomUUID();
    project = Project.builder().id(projectId).codePrefix("TF").name("Taskflow").build();
    adminMember = ProjectMember.builder().project(project).role(ProjectRole.admin).build();
  }

  @Test
  void getStatuses_returnsOrderedStatusesForMember() {
    List<TicketStatusResponse> expected = List.of(
        new TicketStatusResponse(UUID.randomUUID(), "TODO", 0, false, "#64748B", 2L),
        new TicketStatusResponse(UUID.randomUUID(), "DONE", 1, true, "#0D9488", 1L));
    when(projectRepo.findByCodePrefix("TF")).thenReturn(Optional.of(project));
    when(projectMemberRepo.existsByProjectIdAndUserId(projectId, userId)).thenReturn(true);
    when(ticketStatusRepo.findAllWithTicketCountByProjectId(projectId)).thenReturn(expected);

    List<TicketStatusResponse> result = service.getStatuses("TF", userId);

    assertEquals(expected, result);
  }

  @Test
  void getStatuses_throwsForbiddenWhenNotProjectMember() {
    when(projectRepo.findByCodePrefix("TF")).thenReturn(Optional.of(project));
    when(projectMemberRepo.existsByProjectIdAndUserId(projectId, userId)).thenReturn(false);

    assertThrows(ForbiddenException.class, () -> service.getStatuses("TF", userId));
  }

  @Test
  void createStatus_normalizesHexAndAssignsNextSortOrder() {
    when(projectRepo.findByCodePrefix("TF")).thenReturn(Optional.of(project));
    when(projectMemberRepo.findByProjectIdAndUserId(projectId, userId)).thenReturn(Optional.of(adminMember));
    when(ticketStatusRepo.existsByProjectIdAndNameIgnoreCase(projectId, "IN REVIEW")).thenReturn(false);
    when(ticketStatusRepo.findMaxSortOrderByProjectId(projectId)).thenReturn(2);
    when(ticketStatusRepo.save(any(TicketStatus.class))).thenAnswer(inv -> {
      TicketStatus s = inv.getArgument(0);
      s.setId(UUID.randomUUID());
      return s;
    });

    TicketStatusResponse res = service.createStatus(
        "TF",
        userId,
        new CreateTicketStatusRequest("  IN REVIEW  ", "#f59e0b", false));

    assertEquals("IN REVIEW", res.name());
    assertEquals("#F59E0B", res.colorHex());
    assertEquals(3, res.sortOrder());
    assertFalse(res.isDone());
    assertEquals(0L, res.ticketCount());
  }

  @Test
  void createStatus_rejectsNonAdminAndDuplicateName() {
    ProjectMember memberRole = ProjectMember.builder().project(project).role(ProjectRole.member).build();
    when(projectRepo.findByCodePrefix("TF")).thenReturn(Optional.of(project));
    when(projectMemberRepo.findByProjectIdAndUserId(projectId, userId)).thenReturn(Optional.of(memberRole));

    assertThrows(
        ForbiddenException.class,
        () -> service.createStatus("TF", userId, new CreateTicketStatusRequest("QA", "#112233", false)));

    when(projectMemberRepo.findByProjectIdAndUserId(projectId, userId)).thenReturn(Optional.of(adminMember));
    when(ticketStatusRepo.existsByProjectIdAndNameIgnoreCase(projectId, "TODO")).thenReturn(true);

    assertThrows(
        DuplicateResourceException.class,
        () -> service.createStatus("TF", userId, new CreateTicketStatusRequest("TODO", "#112233", false)));
  }

  @Test
  void updateStatus_updatesFieldsAndPreservesTicketCount() {
    UUID statusId = UUID.randomUUID();
    TicketStatus existing = TicketStatus.builder()
        .id(statusId)
        .project(project)
        .name("TODO")
        .colorHex("#64748B")
        .sortOrder(0)
        .isDone(false)
        .build();

    when(projectRepo.findByCodePrefix("TF")).thenReturn(Optional.of(project));
    when(projectMemberRepo.findByProjectIdAndUserId(projectId, userId)).thenReturn(Optional.of(adminMember));
    when(ticketStatusRepo.findByIdAndProjectId(statusId, projectId)).thenReturn(Optional.of(existing));
    when(ticketStatusRepo.existsByProjectIdAndNameIgnoreCaseAndIdNot(projectId, "BACKLOG", statusId))
        .thenReturn(false);
    when(ticketStatusRepo.save(existing)).thenReturn(existing);
    when(ticketRepo.countByTicketStatusId(statusId)).thenReturn(4L);

    TicketStatusResponse updated = service.updateStatus(
        "TF",
        statusId,
        userId,
        new UpdateTicketStatusRequest("BACKLOG", "#9333ea", true));

    assertEquals("BACKLOG", updated.name());
    assertEquals("#9333EA", updated.colorHex());
    assertTrue(updated.isDone());
    assertEquals(4L, updated.ticketCount());
  }

  @Test
  void reorderStatuses_validatesExactIdsAndSavesNewSortOrder() {
    UUID id1 = UUID.randomUUID();
    UUID id2 = UUID.randomUUID();
    TicketStatus s1 = TicketStatus.builder().id(id1).project(project).name("TODO").sortOrder(0).colorHex("#64748B").build();
    TicketStatus s2 = TicketStatus.builder().id(id2).project(project).name("DONE").sortOrder(1).colorHex("#0D9488").build();

    when(projectRepo.findByCodePrefix("TF")).thenReturn(Optional.of(project));
    when(projectMemberRepo.findByProjectIdAndUserId(projectId, userId)).thenReturn(Optional.of(adminMember));
    when(ticketStatusRepo.findAllByProjectIdOrderBySortOrderAsc(projectId)).thenReturn(List.of(s1, s2));

    assertThrows(
        BadRequestException.class,
        () -> service.reorderStatuses("TF", userId, new ReorderTicketStatusesRequest(List.of(id1, id1))));

    assertThrows(
        BadRequestException.class,
        () -> service.reorderStatuses("TF", userId, new ReorderTicketStatusesRequest(List.of(id1, UUID.randomUUID()))));

    List<TicketStatusResponse> expectedAfter = List.of(
        new TicketStatusResponse(id2, "DONE", 0, true, "#0D9488", 0L),
        new TicketStatusResponse(id1, "TODO", 1, false, "#64748B", 0L));
    when(ticketStatusRepo.findAllWithTicketCountByProjectId(projectId)).thenReturn(expectedAfter);

    List<TicketStatusResponse> result = service.reorderStatuses(
        "TF",
        userId,
        new ReorderTicketStatusesRequest(List.of(id2, id1)));

    assertEquals(1, s1.getSortOrder());
    assertEquals(0, s2.getSortOrder());
    assertEquals(expectedAfter, result);
  }

  @Test
  @SuppressWarnings("unchecked")
  void deleteStatus_handlesLastStageActiveTicketsAndReindexesRemaining() {
    UUID id1 = UUID.randomUUID();
    UUID id2 = UUID.randomUUID();
    TicketStatus s1 = TicketStatus.builder().id(id1).project(project).name("TODO").sortOrder(0).colorHex("#64748B").build();
    TicketStatus s2 = TicketStatus.builder().id(id2).project(project).name("DONE").sortOrder(1).colorHex("#0D9488").build();

    when(projectRepo.findByCodePrefix("TF")).thenReturn(Optional.of(project));
    when(projectMemberRepo.findByProjectIdAndUserId(projectId, userId)).thenReturn(Optional.of(adminMember));

    // Reject deleting the sole status in project
    when(ticketStatusRepo.findAllByProjectIdOrderBySortOrderAsc(projectId)).thenReturn(List.of(s1));
    assertThrows(BadRequestException.class, () -> service.deleteStatus("TF", id1, null, userId));

    // Reject deleting when active tickets exist without targetStatusId
    when(ticketStatusRepo.findAllByProjectIdOrderBySortOrderAsc(projectId)).thenReturn(List.of(s1, s2));
    when(ticketRepo.countByTicketStatusId(id1)).thenReturn(3L);
    assertThrows(BadRequestException.class, () -> service.deleteStatus("TF", id1, null, userId));
    verify(ticketRepo, never()).reassignTicketsToStatus(any(), any());

    // Delete with active tickets reassigned to target and sortOrder re-normalized
    service.deleteStatus("TF", id1, id2, userId);

    verify(ticketRepo).reassignTicketsToStatus(id1, s2);
    verify(ticketStatusRepo).delete(s1);
    verify(ticketStatusRepo).flush();
    ArgumentCaptor<List<TicketStatus>> savedCaptor = ArgumentCaptor.forClass(List.class);
    verify(ticketStatusRepo).saveAll(savedCaptor.capture());
    assertEquals(1, savedCaptor.getValue().size());
    assertEquals(0, savedCaptor.getValue().get(0).getSortOrder());
  }
}
