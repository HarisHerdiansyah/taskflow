package com.github.harisherdiansyah.taskflowapi.project;

import com.github.harisherdiansyah.taskflowapi.common.util.ApiResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.SprintRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.SprintResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes project-scoped sprint CRUD endpoints under
 * {@code /api/projects/{codePrefix}/sprints}.
 */
@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class SprintController {

  private final SprintService sprintService;

  @PreAuthorize("@projectAuth.isMember(#codePrefix, principal.id)")
  @GetMapping("/{codePrefix}/sprints")
  public ResponseEntity<ApiResponse<List<SprintResponse>>> getProjectSprints(
    @PathVariable String codePrefix
  ) {
    List<SprintResponse> sprints = sprintService.getSprints(codePrefix);
    return ResponseEntity.ok(
      ApiResponse.success(HttpStatus.OK, "Project sprints retrieved.", sprints)
    );
  }

  @PreAuthorize(
    "@projectAuth.hasAnyRoleAndActive(#codePrefix, principal.id, 'admin', 'maintainer')"
  )
  @PostMapping("/{codePrefix}/sprints")
  public ResponseEntity<ApiResponse<SprintResponse>> createSprint(
    @PathVariable String codePrefix,
    @Valid @RequestBody SprintRequest request
  ) {
    SprintResponse created = sprintService.createSprint(codePrefix, request);
    return ResponseEntity.status(HttpStatus.CREATED).body(
      ApiResponse.success(HttpStatus.CREATED, "Sprint created.", created)
    );
  }

  @PreAuthorize(
    "@projectAuth.hasAnyRoleAndActive(#codePrefix, principal.id, 'admin', 'maintainer')"
  )
  @PutMapping("/{codePrefix}/sprints/{sprintId}")
  public ResponseEntity<ApiResponse<SprintResponse>> updateSprint(
    @PathVariable String codePrefix,
    @PathVariable UUID sprintId,
    @Valid @RequestBody SprintRequest request
  ) {
    SprintResponse updated = sprintService.updateSprint(
      codePrefix,
      sprintId,
      request
    );
    return ResponseEntity.ok(
      ApiResponse.success(HttpStatus.OK, "Sprint updated.", updated)
    );
  }

  @PreAuthorize(
    "@projectAuth.hasAnyRoleAndActive(#codePrefix, principal.id, 'admin', 'maintainer')"
  )
  @DeleteMapping("/{codePrefix}/sprints/{sprintId}")
  public ResponseEntity<ApiResponse<Void>> deleteSprint(
    @PathVariable String codePrefix,
    @PathVariable UUID sprintId
  ) {
    sprintService.deleteSprint(codePrefix, sprintId);
    return ResponseEntity.ok(
      ApiResponse.success(HttpStatus.OK, "Sprint deleted.")
    );
  }
}
