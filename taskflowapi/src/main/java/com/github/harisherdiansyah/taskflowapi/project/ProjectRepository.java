package com.github.harisherdiansyah.taskflowapi.project;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.github.harisherdiansyah.taskflowapi.project.dto.InvitationResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.ProjectMemberResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.ProjectAggregateResponse;

@Repository
public interface ProjectRepository extends JpaRepository<Project, UUID> {
  Optional<Project> findByCodePrefix(String codePrefix);

  boolean existsByCodePrefix(String codePrefix);

  @Query("""
      SELECT new com.github.harisherdiansyah.taskflowapi.project.dto.ProjectMemberResponse(
          CONCAT(u.firstName, ' ', u.lastName),
          u.email,
          pm.role,
          pm.joinedAt
      )
      FROM ProjectMember pm
      JOIN pm.user u
      JOIN pm.project p
      WHERE p.codePrefix = :codePrefix
      """)
  List<ProjectMemberResponse> findProjectMembersByProjectCodePrefix(@Param("codePrefix") String codePrefix);

  default List<ProjectAggregateResponse> findProjectListAgg(UUID userId) {
    return findProjectListAgg(
        userId,
        List.of(ProjectRole.admin, ProjectRole.maintainer),
        ProjectStatus.archived);
  }

  @Query("""
      SELECT new com.github.harisherdiansyah.taskflowapi.project.dto.ProjectAggregateResponse(
          p.name,
          p.codePrefix,
          p.description,
          p.status,
          COUNT(DISTINCT t.id),
          (
              SELECT COUNT(pmSub.id) FROM ProjectMember pmSub
              WHERE pmSub.project = p
          )
      )
      FROM ProjectMember pm
      INNER JOIN pm.project p
      LEFT JOIN Ticket t
        ON t.project = p
        AND (pm.role IN :privilegedRoles OR t.isVisibleToMember = true)
      WHERE pm.user.id = :userId
      GROUP BY p.id, p.name, p.codePrefix, p.description, p.status, p.createdAt
      ORDER BY CASE WHEN p.status = :archivedStatus THEN 1 ELSE 0 END ASC, p.createdAt DESC
      """)
  List<ProjectAggregateResponse> findProjectListAgg(
      @Param("userId") UUID userId,
      @Param("privilegedRoles") List<ProjectRole> privilegedRoles,
      @Param("archivedStatus") ProjectStatus archivedStatus);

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
}
