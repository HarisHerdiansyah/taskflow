package com.github.harisherdiansyah.taskflowapi.invitation;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.github.harisherdiansyah.taskflowapi.invitation.dto.InvitationResponse;

/**
 * Persistence and projection queries for {@link ProjectInvitation}.
 */
@Repository
public interface InvitationRepository extends JpaRepository<ProjectInvitation, UUID> {

  /**
   * Lists invitations for {@code codePrefix} with computed status
   * ({@code Declined}, {@code Active}, or {@code Expired}).
   */
  default List<InvitationResponse> findProjectInvitationsByCodePrefix(String codePrefix) {
    return findProjectInvitationsByCodePrefix(codePrefix, InvitationStatus.declined);
  }

  /**
   * Projection query backing {@link #findProjectInvitationsByCodePrefix(String)},
   * binding the PostgreSQL {@code invitation_status} enum as a parameter.
   */
  @Query("""
      SELECT new com.github.harisherdiansyah.taskflowapi.invitation.dto.InvitationResponse(
          pi.id,
          p.id,
          pi.email,
          u.username,
          CASE
            WHEN pi.status = :declinedStatus
            THEN 'Declined'
            WHEN pi.expiresAt > CURRENT_TIMESTAMP
            THEN 'Active'
            ELSE 'Expired'
          END
      )
      FROM ProjectInvitation pi
      JOIN pi.invitedBy u
      JOIN pi.project p
      WHERE p.codePrefix = :codePrefix
      ORDER BY pi.createdAt DESC
      """)
  List<InvitationResponse> findProjectInvitationsByCodePrefix(
      @Param("codePrefix") String codePrefix,
      @Param("declinedStatus") InvitationStatus declinedStatus);

  /** Finds an invitation scoped to the given project {@code codePrefix}. */
  Optional<ProjectInvitation> findByIdAndProjectCodePrefix(UUID id, String codePrefix);

  /** Finds an invitation by its unique token string. */
  Optional<ProjectInvitation> findByInvitationToken(String invitationToken);
}
