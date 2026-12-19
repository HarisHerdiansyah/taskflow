package com.github.harisherdiansyah.taskflowapi.project;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, UUID> {
  interface ProjectAccess {
    ProjectRole getRole();

    ProjectStatus getStatus();
  }

  Optional<ProjectMember> findByProjectIdAndUserId(UUID projectId, UUID userId);

  boolean existsByProjectIdAndUserId(UUID projectId, UUID userId);

  boolean existsByProjectIdAndUserEmailIgnoreCase(UUID projectId, String email);

  @Query("""
      SELECT pm.role AS role, p.status AS status
      FROM ProjectMember pm
      JOIN pm.project p
      WHERE p.codePrefix = :codePrefix
        AND pm.user.id = :userId
      """)
  Optional<ProjectAccess> findAccessByProjectCodePrefixAndUserId(
      @Param("codePrefix") String codePrefix,
      @Param("userId") UUID userId);
}
