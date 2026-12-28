package com.github.harisherdiansyah.taskflowapi.project;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SprintRepository extends JpaRepository<Sprint, UUID> {
  List<Sprint> findAllByProjectIdOrderByStartDateDesc(UUID projectId);

  Optional<Sprint> findByIdAndProjectId(UUID id, UUID projectId);

  Optional<Sprint> findByProjectCodePrefixAndStatus(
    String codePrefix,
    SprintStatus status
  );

  boolean existsByProjectIdAndTitleIgnoreCase(UUID projectId, String title);

  boolean existsByProjectIdAndTitleIgnoreCaseAndIdNot(
    UUID projectId,
    String title,
    UUID id
  );

  boolean existsByProjectIdAndStatus(UUID projectId, SprintStatus status);

  boolean existsByProjectIdAndStatusAndIdNot(
    UUID projectId,
    SprintStatus status,
    UUID id
  );
}
