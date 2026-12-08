package com.github.harisherdiansyah.taskflowapi.project;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.github.harisherdiansyah.taskflowapi.project.dto.ProjectMemberResponse;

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
}
