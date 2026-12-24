package com.github.harisherdiansyah.taskflowapi.project;

import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;
import com.github.harisherdiansyah.taskflowapi.common.util.ApiResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.KickMemberRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.NewProjectRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.ProjectAggregateResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.ProjectInfoResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.ProjectMemberResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.TransferAdminRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.UpdateMemberRoleRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.UpdateProjectRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes project management endpoints for creating projects and querying
 * project details/members.
 */
@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class ProjectController {

  private final ProjectService projectService;

  @GetMapping
  public ResponseEntity<
    ApiResponse<List<ProjectAggregateResponse>>
  > getProjectList(@AuthenticationPrincipal UserPrincipal userPrincipal) {
    List<ProjectAggregateResponse> response = projectService.getProjectList(
      userPrincipal.getId()
    );
    return ResponseEntity.status(HttpStatus.OK).body(
      ApiResponse.success(HttpStatus.OK, "Project list retrieved.", response)
    );
  }

  @PostMapping
  public ResponseEntity<ApiResponse<Void>> createProject(
    @Valid @RequestBody NewProjectRequest request,
    @AuthenticationPrincipal UserPrincipal userPrincipal
  ) {
    projectService.createProject(request, userPrincipal.getId());
    return ResponseEntity.status(HttpStatus.CREATED).body(
      ApiResponse.success(
        HttpStatus.CREATED,
        "New project has been initialized."
      )
    );
  }

  @PreAuthorize("@projectAuth.isMember(#codePrefix, principal.id)")
  @GetMapping("/{codePrefix}")
  public ResponseEntity<ApiResponse<ProjectInfoResponse>> getProjectInfo(
    @PathVariable String codePrefix
  ) {
    ProjectInfoResponse response = projectService.getProjectInfo(codePrefix);
    return ResponseEntity.status(HttpStatus.OK).body(
      ApiResponse.success(
        HttpStatus.OK,
        "Project information retrieved.",
        response
      )
    );
  }

  @PreAuthorize(
    "@projectAuth.hasAnyRoleAndActive(#codePrefix, principal.id, 'admin', 'maintainer')"
  )
  @PatchMapping("/{codePrefix}")
  public ResponseEntity<ApiResponse<ProjectInfoResponse>> updateProject(
    @PathVariable String codePrefix,
    @Valid @RequestBody UpdateProjectRequest request
  ) {
    ProjectInfoResponse response = projectService.updateProject(
      codePrefix,
      request
    );
    return ResponseEntity.status(HttpStatus.OK).body(
      ApiResponse.success(
        HttpStatus.OK,
        "Project information updated.",
        response
      )
    );
  }

  @PreAuthorize("@projectAuth.isAdminAndActive(#codePrefix, principal.id)")
  @DeleteMapping("/{codePrefix}")
  public ResponseEntity<ApiResponse<Void>> archiveProject(
    @PathVariable String codePrefix
  ) {
    projectService.archiveProject(codePrefix);
    return ResponseEntity.status(HttpStatus.OK).body(
      ApiResponse.success(HttpStatus.OK, "Project has been archived.")
    );
  }

  @PreAuthorize("@projectAuth.isAdmin(#codePrefix, principal.id)")
  @PostMapping("/{codePrefix}/unarchive")
  public ResponseEntity<ApiResponse<ProjectInfoResponse>> unarchiveProject(
    @PathVariable String codePrefix
  ) {
    ProjectInfoResponse response = projectService.unarchiveProject(codePrefix);
    return ResponseEntity.status(HttpStatus.OK).body(
      ApiResponse.success(
        HttpStatus.OK,
        "Project has been unarchived.",
        response
      )
    );
  }

  @PreAuthorize("@projectAuth.isMember(#codePrefix, principal.id)")
  @GetMapping("/{codePrefix}/members")
  public ResponseEntity<
    ApiResponse<List<ProjectMemberResponse>>
  > getProjectMembers(@PathVariable String codePrefix) {
    List<ProjectMemberResponse> response = projectService.getProjectMembers(
      codePrefix
    );
    return ResponseEntity.status(HttpStatus.OK).body(
      ApiResponse.success(HttpStatus.OK, "Member data retrieved.", response)
    );
  }

  /** Allows a non-admin member to leave the project, even when archived. */
  @PreAuthorize("@projectAuth.isMember(#codePrefix, principal.id)")
  @PostMapping("/{codePrefix}/leave")
  public ResponseEntity<ApiResponse<Void>> leaveProject(
    @PathVariable String codePrefix,
    @AuthenticationPrincipal UserPrincipal userPrincipal
  ) {
    projectService.leaveProject(codePrefix, userPrincipal.getId());
    return ResponseEntity.status(HttpStatus.OK).body(
      ApiResponse.success(HttpStatus.OK, "You have left the project.")
    );
  }

  /** Transfers project admin ownership and creator ID to another member. */
  @PreAuthorize("@projectAuth.isAdmin(#codePrefix, principal.id)")
  @PostMapping("/{codePrefix}/transfer")
  public ResponseEntity<ApiResponse<Void>> transferAdmin(
    @PathVariable String codePrefix,
    @Valid @RequestBody TransferAdminRequest request,
    @AuthenticationPrincipal UserPrincipal userPrincipal
  ) {
    projectService.transferAdmin(
      codePrefix,
      userPrincipal.getId(),
      request.targetUserId()
    );
    return ResponseEntity.status(HttpStatus.OK).body(
      ApiResponse.success(HttpStatus.OK, "Project ownership transferred.")
    );
  }

  /** Updates another project member's role between maintainer and member. */
  @PreAuthorize("@projectAuth.isAdminAndActive(#codePrefix, principal.id)")
  @PatchMapping("/{codePrefix}/members/{userId}/role")
  public ResponseEntity<ApiResponse<Void>> updateMemberRole(
    @PathVariable String codePrefix,
    @PathVariable UUID userId,
    @Valid @RequestBody UpdateMemberRoleRequest request,
    @AuthenticationPrincipal UserPrincipal userPrincipal
  ) {
    projectService.updateMemberRole(
      codePrefix,
      userPrincipal.getId(),
      userId,
      request.role()
    );
    return ResponseEntity.status(HttpStatus.OK).body(
      ApiResponse.success(HttpStatus.OK, "Member role updated.")
    );
  }

  /** Removes a {@code maintainer} or {@code member} from an active project. */
  @PreAuthorize("@projectAuth.hasAnyRoleAndActive(#codePrefix, principal.id, 'admin', 'maintainer')")
  @PostMapping("/{codePrefix}/members/kick")
  public ResponseEntity<ApiResponse<Void>> kickProjectMember(
    @PathVariable String codePrefix,
    @Valid @RequestBody KickMemberRequest request,
    @AuthenticationPrincipal UserPrincipal userPrincipal
  ) {
    projectService.kickMember(
      codePrefix,
      userPrincipal.getId(),
      request.userId()
    );
    return ResponseEntity.status(HttpStatus.OK).body(
      ApiResponse.success(HttpStatus.OK, "Member removed from the project.")
    );
  }
}
