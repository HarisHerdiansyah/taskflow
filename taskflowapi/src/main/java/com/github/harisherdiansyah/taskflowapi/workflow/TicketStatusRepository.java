package com.github.harisherdiansyah.taskflowapi.workflow;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.github.harisherdiansyah.taskflowapi.workflow.dto.TicketStatusResponse;

@Repository
public interface TicketStatusRepository extends JpaRepository<TicketStatus, UUID> {
  List<TicketStatus> findAllByProjectIdOrderBySortOrderAsc(UUID projectId);

  Optional<TicketStatus> findFirstByProjectIdOrderBySortOrderAsc(UUID projectId);

  Optional<TicketStatus> findByIdAndProjectId(UUID id, UUID projectId);

  boolean existsByProjectIdAndNameIgnoreCase(UUID projectId, String name);

  boolean existsByProjectIdAndNameIgnoreCaseAndIdNot(UUID projectId, String name, UUID id);

  @Query("SELECT COALESCE(MAX(ts.sortOrder), -1) FROM TicketStatus ts WHERE ts.project.id = :projectId")
  int findMaxSortOrderByProjectId(@Param("projectId") UUID projectId);

  @Query("""
      SELECT new com.github.harisherdiansyah.taskflowapi.workflow.dto.TicketStatusResponse(
          ts.id,
          ts.name,
          ts.sortOrder,
          ts.isDone,
          ts.colorHex,
          COUNT(t.id)
      )
      FROM TicketStatus ts
      LEFT JOIN Ticket t ON t.ticketStatus = ts
      WHERE ts.project.id = :projectId
      GROUP BY ts.id, ts.name, ts.sortOrder, ts.isDone, ts.colorHex
      ORDER BY ts.sortOrder ASC
      """)
  List<TicketStatusResponse> findAllWithTicketCountByProjectId(@Param("projectId") UUID projectId);
}
