package com.github.harisherdiansyah.taskflowapi.ticket;

import com.github.harisherdiansyah.taskflowapi.project.ProjectRole;
import com.github.harisherdiansyah.taskflowapi.project.ProjectStatus;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.BoardStatusResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.MyTicketResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.ProjectTicketListItemResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.ProjectTicketResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.TicketInfoResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.CommentResponse;
import com.github.harisherdiansyah.taskflowapi.workflow.TicketStatus;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface TicketRepository extends JpaRepository<Ticket, UUID> {
  long countByTicketStatusId(UUID ticketStatusId);

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query(
    "UPDATE Ticket t SET t.ticketStatus = :targetStatus WHERE t.ticketStatus.id = :sourceStatusId"
  )
  int reassignTicketsToStatus(
    @Param("sourceStatusId") UUID sourceStatusId,
    @Param("targetStatus") TicketStatus targetStatus
  );

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query("UPDATE Ticket t SET t.sprint = null WHERE t.sprint.id = :sprintId")
  int clearSprintFromTickets(@Param("sprintId") UUID sprintId);

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query(
    "UPDATE Ticket t SET t.assignee = null, t.assignedAt = null WHERE t.assignee.id = :memberId"
  )
  int unassignTicketsByAssigneeMemberId(@Param("memberId") UUID memberId);

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query(
    "UPDATE Ticket t SET t.reporter = null WHERE t.reporter.id = :memberId"
  )
  int clearReporterByMemberId(@Param("memberId") UUID memberId);

  /** Atomically increments and returns the project's next ticket counter value. */
  @Query(
    value = """
      UPDATE projects
      SET ticket_counter = ticket_counter + 1
      WHERE code_prefix = :codePrefix
      RETURNING ticket_counter
    """,
    nativeQuery = true
  )
  Integer incrementAndGetTicketCounter(@Param("codePrefix") String codePrefix);

  @Query(
    """
    SELECT new com.github.harisherdiansyah.taskflowapi.ticket.dto.BoardStatusResponse(
      ts.id, ts.name, ts.sortOrder, ts.colorHex, ts.isDone
    )
    FROM TicketStatus ts
    JOIN ts.project p
    WHERE p.codePrefix = :codePrefix
    ORDER BY ts.sortOrder ASC
    """
  )
  List<BoardStatusResponse> findBoardStatuses(
    @Param("codePrefix") String codePrefix
  );

  @Query(
    """
    SELECT new com.github.harisherdiansyah.taskflowapi.ticket.dto.ProjectTicketResponse(
        t.id,
        t.code,
        t.title,
        t.priority,
        ts.name,
        CASE
          WHEN uAssignee.id IS NOT NULL
          THEN CONCAT(uAssignee.firstName, ' ', uAssignee.lastName)
          ELSE NULL
        END,
        t.dueDate,
        t.version,
        t.isVisibleToMember
    )
    FROM Ticket t
    JOIN t.ticketStatus ts
    JOIN t.project p
    JOIN p.members pmCaller
    LEFT JOIN t.assignee pmAssignee
    LEFT JOIN pmAssignee.user uAssignee
    WHERE p.codePrefix = :codePrefix
      AND t.sprint.id = :sprintId
      AND pmCaller.user.id = :userId
      AND (
        pmCaller.role IN :privilegedRoles
        OR t.isVisibleToMember = true
      )
    ORDER BY ts.sortOrder ASC, t.createdAt DESC
    """
  )
  List<ProjectTicketResponse> findProjectTickets(
    @Param("codePrefix") String codePrefix,
    @Param("sprintId") UUID sprintId,
    @Param("userId") UUID userId,
    @Param("privilegedRoles") List<ProjectRole> privilegedRoles
  );

  @Query(
    value = """
    SELECT new com.github.harisherdiansyah.taskflowapi.ticket.dto.ProjectTicketListItemResponse(
        t.id,
        sp.title,
        t.code,
        t.title,
        ts.name,
        ts.colorHex,
        t.priority,
        CASE
          WHEN uAssignee.id IS NOT NULL
          THEN CONCAT(uAssignee.firstName, ' ', uAssignee.lastName)
          ELSE NULL
        END,
        CASE
          WHEN uReporter.id IS NOT NULL
          THEN CONCAT(uReporter.firstName, ' ', uReporter.lastName)
          ELSE NULL
        END,
        t.dueDate,
        t.isVisibleToMember
    )
    FROM Ticket t
    JOIN t.ticketStatus ts
    JOIN t.project p
    JOIN p.members pmCaller
    LEFT JOIN t.sprint sp
    LEFT JOIN t.assignee pmAssignee
    LEFT JOIN pmAssignee.user uAssignee
    LEFT JOIN t.reporter pmReporter
    LEFT JOIN pmReporter.user uReporter
    WHERE p.codePrefix = :codePrefix
      AND pmCaller.user.id = :userId
      AND (
        pmCaller.role IN :privilegedRoles
        OR t.isVisibleToMember = true
      )
      AND (CAST(:sprintId AS uuid) IS NULL OR sp.id = :sprintId)
      AND (CAST(:statusId AS uuid) IS NULL OR ts.id = :statusId)
      AND (CAST(:priority AS string) IS NULL OR t.priority = :priority)
      AND (CAST(:dueFrom AS OffsetDateTime) IS NULL OR t.dueDate >= :dueFrom)
      AND (CAST(:dueTo AS OffsetDateTime) IS NULL OR t.dueDate <= :dueTo)
    ORDER BY t.createdAt DESC, t.code DESC
    """,
    countQuery = """
    SELECT COUNT(t.id)
    FROM Ticket t
    JOIN t.project p
    JOIN p.members pmCaller
    JOIN t.ticketStatus ts
    LEFT JOIN t.sprint sp
    WHERE p.codePrefix = :codePrefix
      AND pmCaller.user.id = :userId
      AND (
        pmCaller.role IN :privilegedRoles
        OR t.isVisibleToMember = true
      )
      AND (CAST(:sprintId AS uuid) IS NULL OR sp.id = :sprintId)
      AND (CAST(:statusId AS uuid) IS NULL OR ts.id = :statusId)
      AND (CAST(:priority AS string) IS NULL OR t.priority = :priority)
      AND (CAST(:dueFrom AS OffsetDateTime) IS NULL OR t.dueDate >= :dueFrom)
      AND (CAST(:dueTo AS OffsetDateTime) IS NULL OR t.dueDate <= :dueTo)
    """
  )
  Page<ProjectTicketListItemResponse> findProjectTicketList(
    @Param("codePrefix") String codePrefix,
    @Param("userId") UUID userId,
    @Param("privilegedRoles") List<ProjectRole> privilegedRoles,
    @Param("sprintId") UUID sprintId,
    @Param("statusId") UUID statusId,
    @Param("priority") TicketPriority priority,
    @Param("dueFrom") OffsetDateTime dueFrom,
    @Param("dueTo") OffsetDateTime dueTo,
    Pageable pageable
  );

  @Query(
    """
    SELECT new com.github.harisherdiansyah.taskflowapi.ticket.dto.TicketInfoResponse(
        t.id,
        t.code,
        p.codePrefix,
        t.title,
        t.description,
        ts.id,
        ts.name,
        uAssignee.id,
        CASE
          WHEN uAssignee.id IS NOT NULL
          THEN CONCAT(uAssignee.firstName, ' ', uAssignee.lastName)
          ELSE NULL
        END,
        uReporter.id,
        CASE
          WHEN uReporter.id IS NOT NULL
          THEN CONCAT(uReporter.firstName, ' ', uReporter.lastName)
          ELSE NULL
        END,
        t.priority,
        t.dueDate,
        t.version,
        t.isVisibleToMember,
        sp.id,
        sp.title
    )
    FROM Ticket t
    JOIN t.ticketStatus ts
    JOIN t.project p
    JOIN p.members pmCaller
    LEFT JOIN t.sprint sp
    LEFT JOIN t.assignee pmAssignee
    LEFT JOIN pmAssignee.user uAssignee
    LEFT JOIN t.reporter pmReporter
    LEFT JOIN pmReporter.user uReporter
    WHERE t.code = :code
      AND pmCaller.user.id = :userId
      AND (
        pmCaller.role IN :privilegedRoles
        OR t.isVisibleToMember = true
      )
    """
  )
  Optional<TicketInfoResponse> findTicketDetail(
    @Param("code") String code,
    @Param("userId") UUID userId,
    @Param("privilegedRoles") List<ProjectRole> privilegedRoles
  );

  Optional<Ticket> findByCode(String code);

  @Query(
    value = """
    SELECT new com.github.harisherdiansyah.taskflowapi.ticket.dto.MyTicketResponse(
        t.code,
        t.title,
        ts.name,
        t.priority,
        t.dueDate
    )
    FROM Ticket t
    JOIN t.ticketStatus ts
    JOIN t.project p
    JOIN t.assignee pmAssignee
    WHERE pmAssignee.user.id = :userId
      AND ts.isDone = false
      AND p.status <> :archivedStatus
      AND (
        pmAssignee.role IN :privilegedRoles
        OR t.isVisibleToMember = true
      )
    ORDER BY t.priority DESC, t.dueDate ASC, t.createdAt DESC
    """,
    countQuery = """
    SELECT COUNT(t.id)
    FROM Ticket t
    JOIN t.ticketStatus ts
    JOIN t.project p
    JOIN t.assignee pmAssignee
    WHERE pmAssignee.user.id = :userId
      AND ts.isDone = false
      AND p.status <> :archivedStatus
      AND (
        pmAssignee.role IN :privilegedRoles
        OR t.isVisibleToMember = true
      )
    """
  )
  Page<MyTicketResponse> findMyActiveTickets(
    @Param("userId") UUID userId,
    @Param("archivedStatus") ProjectStatus archivedStatus,
    @Param("privilegedRoles") List<ProjectRole> privilegedRoles,
    Pageable pageable
  );

  @Query(
    """
    SELECT new com.github.harisherdiansyah.taskflowapi.ticket.dto.CommentResponse(
      c.id,
      t.code,
      u.id,
      COALESCE(CONCAT(u.firstName, ' ', u.lastName), 'Former member'),
      c.content,
      c.isEdited,
      c.createdAt,
      c.updatedAt
    )
    FROM Comment c
    JOIN c.ticket t
    LEFT JOIN c.sender s
    LEFT JOIN s.user u
    WHERE t.code = :ticketCode
    ORDER BY c.createdAt ASC, c.id ASC
    """
  )
  List<CommentResponse> findCommentsByTicketCode(
    @Param("ticketCode") String ticketCode
  );
}
