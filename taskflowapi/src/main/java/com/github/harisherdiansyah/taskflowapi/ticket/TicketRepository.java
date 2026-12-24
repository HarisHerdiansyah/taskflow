package com.github.harisherdiansyah.taskflowapi.ticket;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.github.harisherdiansyah.taskflowapi.workflow.TicketStatus;

@Repository
public interface TicketRepository extends JpaRepository<Ticket, UUID> {
  long countByTicketStatusId(UUID ticketStatusId);

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query("UPDATE Ticket t SET t.ticketStatus = :targetStatus WHERE t.ticketStatus.id = :sourceStatusId")
  int reassignTicketsToStatus(
      @Param("sourceStatusId") UUID sourceStatusId,
      @Param("targetStatus") TicketStatus targetStatus);
}
