package com.github.harisherdiansyah.taskflowapi.project;

import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ConflictException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DuplicateResourceException;
import com.github.harisherdiansyah.taskflowapi.project.dto.SprintRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.SprintResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.TicketRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages project sprints ({@link Sprint}), enforcing date ordering, unique
 * sprint titles per project, and at most one {@code active} sprint per project.
 */
@Service
@RequiredArgsConstructor
public class SprintService {

  private final ProjectRepository projectRepo;
  private final SprintRepository sprintRepo;
  private final TicketRepository ticketRepo;

  /** Returns all sprints for the project ordered by {@code startDate} descending. */
  @Transactional(readOnly = true)
  public List<SprintResponse> getSprints(String codePrefix) {
    Project project = findProjectOrThrow(codePrefix);
    return sprintRepo
      .findAllByProjectIdOrderByStartDateDesc(project.getId())
      .stream()
      .map(this::toResponse)
      .toList();
  }

  /** Creates a new sprint within the project matching {@code codePrefix}. */
  @Transactional
  public SprintResponse createSprint(String codePrefix, SprintRequest request) {
    Project project = findProjectOrThrow(codePrefix);
    validateDateRange(request);

    String trimmedTitle = request.title().trim();
    if (
      sprintRepo.existsByProjectIdAndTitleIgnoreCase(
        project.getId(),
        trimmedTitle
      )
    ) {
      throw new DuplicateResourceException(
        "Sprint title already exists in this project."
      );
    }

    if (
      request.status() == SprintStatus.active &&
      sprintRepo.existsByProjectIdAndStatus(
        project.getId(),
        SprintStatus.active
      )
    ) {
      throw new ConflictException(
        "Another sprint is already active in this project."
      );
    }

    Sprint saved = sprintRepo.saveAndFlush(
      Sprint.builder()
        .project(project)
        .title(trimmedTitle)
        .description(normalizeDescription(request.description()))
        .status(request.status())
        .startDate(request.startDate())
        .endDate(request.endDate())
        .build()
    );

    return toResponse(saved);
  }

  /** Updates all mutable fields of an existing sprint scoped to {@code codePrefix}. */
  @Transactional
  public SprintResponse updateSprint(
    String codePrefix,
    UUID sprintId,
    SprintRequest request
  ) {
    Project project = findProjectOrThrow(codePrefix);
    validateDateRange(request);

    Sprint sprint = sprintRepo
      .findByIdAndProjectId(sprintId, project.getId())
      .orElseThrow(() -> new DataNotFoundException("Sprint not found."));

    String trimmedTitle = request.title().trim();
    if (
      sprintRepo.existsByProjectIdAndTitleIgnoreCaseAndIdNot(
        project.getId(),
        trimmedTitle,
        sprintId
      )
    ) {
      throw new DuplicateResourceException(
        "Sprint title already exists in this project."
      );
    }

    if (
      request.status() == SprintStatus.active &&
      sprintRepo.existsByProjectIdAndStatusAndIdNot(
        project.getId(),
        SprintStatus.active,
        sprintId
      )
    ) {
      throw new ConflictException(
        "Another sprint is already active in this project."
      );
    }

    sprint.setTitle(trimmedTitle);
    sprint.setDescription(normalizeDescription(request.description()));
    sprint.setStatus(request.status());
    sprint.setStartDate(request.startDate());
    sprint.setEndDate(request.endDate());

    Sprint saved = sprintRepo.saveAndFlush(sprint);
    return toResponse(saved);
  }

  /** Deletes a sprint scoped to {@code codePrefix}; linked tickets return to backlog. */
  @Transactional
  public void deleteSprint(String codePrefix, UUID sprintId) {
    Project project = findProjectOrThrow(codePrefix);
    sprintRepo
      .findByIdAndProjectId(sprintId, project.getId())
      .orElseThrow(() -> new DataNotFoundException("Sprint not found."));

    ticketRepo.clearSprintFromTickets(sprintId);
    sprintRepo.deleteById(sprintId);
    sprintRepo.flush();
  }

  private Project findProjectOrThrow(String codePrefix) {
    return projectRepo
      .findByCodePrefix(codePrefix)
      .orElseThrow(() ->
        new DataNotFoundException(
          String.format("Project (%s) not found.", codePrefix)
        )
      );
  }

  private void validateDateRange(SprintRequest request) {
    if (!request.endDate().isAfter(request.startDate())) {
      throw new BadRequestException("End date must be after start date.");
    }
  }

  private String normalizeDescription(String description) {
    return description == null ? "" : description.trim();
  }

  private SprintResponse toResponse(Sprint sprint) {
    return new SprintResponse(
      sprint.getId(),
      sprint.getProject().getId(),
      sprint.getTitle(),
      sprint.getDescription(),
      sprint.getStatus(),
      sprint.getStartDate(),
      sprint.getEndDate()
    );
  }
}
