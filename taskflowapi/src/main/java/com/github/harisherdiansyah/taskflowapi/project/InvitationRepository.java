package com.github.harisherdiansyah.taskflowapi.project;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.github.harisherdiansyah.taskflowapi.project.dto.InvitationResponse;

@Repository
public interface InvitationRepository extends JpaRepository<ProjectInvitation, UUID> {
  @Query("""
      SELECT new com.github.harisherdiansyah.taskflowapi.project.dto.InvitationResponse(
          pi.id,
          p.id,
          pi.email,
          u.username,
          CASE
            WHEN pi.expiresAt > CURRENT_TIMESTAMP
            THEN 'Active' ELSE 'Expired'
          END
      )
      FROM ProjectInvitation pi
      JOIN pi.invitedBy u
      JOIN pi.project p
      WHERE p.codePrefix = :codePrefix
      ORDER BY pi.createdAt DESC
      """)
  List<InvitationResponse> findProjectInvitationsByCodePrefix(@Param("codePrefix") String codePrefix);

  Optional<ProjectInvitation> findByIdAndProjectCodePrefix(UUID id, String codePrefix);
}
