package com.github.harisherdiansyah.taskflowapi.ticket;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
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

import lombok.RequiredArgsConstructor;

/**
 * Manages workflow stages ({@link TicketStatus}) for a project, including
 * creation, color/name updates, reordering, and safe deletion with ticket
 * reassignment.
 */
@Service
@RequiredArgsConstructor
public class TicketStatusService {
  private final ProjectRepository projectRepo;
  private final ProjectMemberRepository projectMemberRepo;
  private final TicketStatusRepository ticketStatusRepo;
  private final TicketRepository ticketRepo;

  /** Returns all workflow stages for the project ordered by {@code sortOrder}. */
  @Transactional(readOnly = true)
  public List<TicketStatusResponse> getStatuses(String codePrefix, UUID userId) {
    Project project = findProjectOrThrow(codePrefix);
    requireProjectMember(project.getId(), userId);
    return ticketStatusRepo.findAllWithTicketCountByProjectId(project.getId());
  }

  /** Creates a new workflow stage appended to the end of the project's board. */
  @Transactional
  public TicketStatusResponse createStatus(String codePrefix, UUID userId, CreateTicketStatusRequest request) {
    Project project = findProjectOrThrow(codePrefix);
    requireProjectAdmin(project.getId(), userId);

    String trimmedName = request.name().trim();
    if (ticketStatusRepo.existsByProjectIdAndNameIgnoreCase(project.getId(), trimmedName)) {
      throw new DuplicateResourceException("Status name already exists in this project.");
    }

    int nextOrder = ticketStatusRepo.findMaxSortOrderByProjectId(project.getId()) + 1;
    TicketStatus saved = ticketStatusRepo.save(TicketStatus.builder()
        .project(project)
        .name(trimmedName)
        .colorHex(normalizeColorHex(request.colorHex()))
        .isDone(request.isDone())
        .sortOrder(nextOrder)
        .build());

    return toResponse(saved, 0L);
  }

  /** Updates the name, hex color, and done-flag of an existing workflow stage. */
  @Transactional
  public TicketStatusResponse updateStatus(
      String codePrefix,
      UUID statusId,
      UUID userId,
      UpdateTicketStatusRequest request) {
    Project project = findProjectOrThrow(codePrefix);
    requireProjectAdmin(project.getId(), userId);

    TicketStatus status = ticketStatusRepo.findByIdAndProjectId(statusId, project.getId())
        .orElseThrow(() -> new DataNotFoundException("Ticket status not found."));

    String trimmedName = request.name().trim();
    if (ticketStatusRepo.existsByProjectIdAndNameIgnoreCaseAndIdNot(project.getId(), trimmedName, statusId)) {
      throw new DuplicateResourceException("Status name already exists in this project.");
    }

    status.setName(trimmedName);
    status.setColorHex(normalizeColorHex(request.colorHex()));
    status.setDone(request.isDone());

    TicketStatus saved = ticketStatusRepo.save(status);
    long ticketCount = ticketRepo.countByTicketStatusId(statusId);
    return toResponse(saved, ticketCount);
  }

  /** Updates the display order of every workflow stage in the project. */
  @Transactional
  public List<TicketStatusResponse> reorderStatuses(
      String codePrefix,
      UUID userId,
      ReorderTicketStatusesRequest request) {
    Project project = findProjectOrThrow(codePrefix);
    requireProjectAdmin(project.getId(), userId);

    List<TicketStatus> existing = ticketStatusRepo.findAllByProjectIdOrderBySortOrderAsc(project.getId());
    List<UUID> requestedIds = request.statusIds();

    if (requestedIds.size() != existing.size() || new HashSet<>(requestedIds).size() != requestedIds.size()) {
      throw new BadRequestException("Status order list must contain every status in the project exactly once.");
    }

    Map<UUID, TicketStatus> byId = existing.stream()
        .collect(Collectors.toMap(TicketStatus::getId, Function.identity()));

    List<TicketStatus> reordered = new ArrayList<>(requestedIds.size());
    for (int i = 0; i < requestedIds.size(); i++) {
      TicketStatus status = byId.get(requestedIds.get(i));
      if (status == null) {
        throw new BadRequestException("Status order list must contain every status in the project exactly once.");
      }
      status.setSortOrder(i);
      reordered.add(status);
    }

    ticketStatusRepo.saveAll(reordered);
    return ticketStatusRepo.findAllWithTicketCountByProjectId(project.getId());
  }

  /**
   * Deletes a workflow stage, reassigning active tickets to
   * {@code targetStatusId} when tickets exist, then normalizes remaining
   * {@code sortOrder} values.
   */
  @Transactional
  public void deleteStatus(String codePrefix, UUID statusId, UUID targetStatusId, UUID userId) {
    Project project = findProjectOrThrow(codePrefix);
    requireProjectAdmin(project.getId(), userId);

    List<TicketStatus> allStatuses = ticketStatusRepo.findAllByProjectIdOrderBySortOrderAsc(project.getId());
    TicketStatus source = allStatuses.stream()
        .filter(status -> status.getId().equals(statusId))
        .findFirst()
        .orElseThrow(() -> new DataNotFoundException("Ticket status not found."));

    if (allStatuses.size() <= 1) {
      throw new BadRequestException("Project must have at least one status.");
    }

    long ticketCount = ticketRepo.countByTicketStatusId(statusId);
    if (ticketCount > 0) {
      if (targetStatusId == null) {
        throw new BadRequestException("Active tickets must be moved to another status before deleting this stage.");
      }
      if (targetStatusId.equals(statusId)) {
        throw new BadRequestException("Target status must be different from the deleted status.");
      }

      TicketStatus target = allStatuses.stream()
          .filter(status -> status.getId().equals(targetStatusId))
          .findFirst()
          .orElseThrow(() -> new DataNotFoundException("Target ticket status not found."));

      ticketRepo.reassignTicketsToStatus(statusId, target);
    }

    ticketStatusRepo.delete(source);
    ticketStatusRepo.flush();

    List<TicketStatus> remaining = allStatuses.stream()
        .filter(status -> !status.getId().equals(statusId))
        .toList();
    for (int i = 0; i < remaining.size(); i++) {
      remaining.get(i).setSortOrder(i);
    }
    ticketStatusRepo.saveAll(remaining);
  }

  /** Finds a project by its {@code codePrefix} or throws {@link DataNotFoundException}. */
  private Project findProjectOrThrow(String codePrefix) {
    return projectRepo.findByCodePrefix(codePrefix)
        .orElseThrow(() -> new DataNotFoundException(String.format("Project (%s) not found.", codePrefix)));
  }

  /** Ensures the caller belongs to the project. */
  private void requireProjectMember(UUID projectId, UUID userId) {
    if (!projectMemberRepo.existsByProjectIdAndUserId(projectId, userId)) {
      throw new ForbiddenException("You are not a member of this project.");
    }
  }

  /** Ensures the caller holds the {@code admin} role on the project. */
  private void requireProjectAdmin(UUID projectId, UUID userId) {
    ProjectMember member = projectMemberRepo.findByProjectIdAndUserId(projectId, userId)
        .orElseThrow(() -> new ForbiddenException("Only project admins can manage workflow stages."));
    if (member.getRole() != ProjectRole.admin) {
      throw new ForbiddenException("Only project admins can manage workflow stages.");
    }
  }

  private String normalizeColorHex(String colorHex) {
    return colorHex.trim().toUpperCase(Locale.ROOT);
  }

  private TicketStatusResponse toResponse(TicketStatus status, long ticketCount) {
    return new TicketStatusResponse(
        status.getId(),
        status.getName(),
        status.getSortOrder(),
        status.isDone(),
        status.getColorHex(),
        ticketCount);
  }
}
