package com.github.harisherdiansyah.taskflowapi.ticket;

import java.util.List;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.github.harisherdiansyah.taskflowapi.common.event.ProjectCreatedEvent;
import com.github.harisherdiansyah.taskflowapi.project.Project;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class TicketEventListener {
  private final TicketStatusRepository ticketStatusRepo;
  private final EntityManager entityManager;

  /**
   * Seeds the default workflow stages ({@code TODO}, {@code IN PROGRESS},
   * {@code DONE}) whenever a new project is created.
   */
  @EventListener
  public void onProjectCreated(ProjectCreatedEvent event) {
    Project projectRef = entityManager.getReference(Project.class, event.projectId());

    List<TicketStatus> defaultStatuses = List.of(
        TicketStatus.builder()
            .project(projectRef)
            .name("TODO")
            .sortOrder(0)
            .isDone(false)
            .build(),
        TicketStatus.builder()
            .project(projectRef)
            .name("IN PROGRESS")
            .sortOrder(1)
            .isDone(false)
            .build(),
        TicketStatus.builder()
            .project(projectRef)
            .name("DONE")
            .sortOrder(2)
            .isDone(true)
            .build());

    ticketStatusRepo.saveAll(defaultStatuses);
  }
}
