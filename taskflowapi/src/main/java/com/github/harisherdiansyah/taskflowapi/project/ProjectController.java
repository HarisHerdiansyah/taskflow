package com.github.harisherdiansyah.taskflowapi.project;

import java.util.List;
import java.util.UUID;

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

import com.github.harisherdiansyah.taskflowapi.common.util.ApiResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.CreateInvitationRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.InvitationResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.NewProjectRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.ProjectAggregateResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.ProjectInfoResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.ProjectMemberResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.UpdateProjectRequest;
import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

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
  public ResponseEntity<ApiResponse<List<ProjectAggregateResponse>>> getProjectList(
      @AuthenticationPrincipal UserPrincipal userPrincipal) {
    List<ProjectAggregateResponse> response = projectService.getProjectList(userPrincipal.getId());
    return ResponseEntity.status(HttpStatus.OK)
        .body(ApiResponse.success(HttpStatus.OK, "Project list retrieved.", response));
  }

  @PostMapping
  public ResponseEntity<ApiResponse<Void>> createProject(@Valid @RequestBody NewProjectRequest request,
      @AuthenticationPrincipal UserPrincipal userPrincipal) {
    projectService.createProject(request, userPrincipal.getId());
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(ApiResponse.success(HttpStatus.CREATED, "New project has been initialized."));
  }

  @PreAuthorize("@projectAuth.isMember(#codePrefix, principal.id)")
  @GetMapping("/{codePrefix}")
  public ResponseEntity<ApiResponse<ProjectInfoResponse>> getProjectInfo(@PathVariable String codePrefix) {
    ProjectInfoResponse response = projectService.getProjectInfo(codePrefix);
    return ResponseEntity.status(HttpStatus.OK)
        .body(ApiResponse.success(HttpStatus.OK, "Project information retrieved.", response));
  }

  @PreAuthorize("@projectAuth.isAdminAndActive(#codePrefix, principal.id)")
  @PatchMapping("/{codePrefix}")
  public ResponseEntity<ApiResponse<ProjectInfoResponse>> updateProject(
      @PathVariable String codePrefix,
      @Valid @RequestBody UpdateProjectRequest request) {
    ProjectInfoResponse response = projectService.updateProject(codePrefix, request);
    return ResponseEntity.status(HttpStatus.OK)
        .body(ApiResponse.success(HttpStatus.OK, "Project information updated.", response));
  }

  @PreAuthorize("@projectAuth.isAdminAndActive(#codePrefix, principal.id)")
  @DeleteMapping("/{codePrefix}")
  public ResponseEntity<ApiResponse<Void>> archiveProject(@PathVariable String codePrefix) {
    projectService.archiveProject(codePrefix);
    return ResponseEntity.status(HttpStatus.OK)
        .body(ApiResponse.success(HttpStatus.OK, "Project has been archived."));
  }

  @PreAuthorize("@projectAuth.isAdmin(#codePrefix, principal.id)")
  @PostMapping("/{codePrefix}/unarchive")
  public ResponseEntity<ApiResponse<ProjectInfoResponse>> unarchiveProject(@PathVariable String codePrefix) {
    ProjectInfoResponse response = projectService.unarchiveProject(codePrefix);
    return ResponseEntity.status(HttpStatus.OK)
        .body(ApiResponse.success(HttpStatus.OK, "Project has been unarchived.", response));
  }

  @PreAuthorize("@projectAuth.isMember(#codePrefix, principal.id)")
  @GetMapping("/{codePrefix}/members")
  public ResponseEntity<ApiResponse<List<ProjectMemberResponse>>> getProjectMembers(@PathVariable String codePrefix) {
    List<ProjectMemberResponse> response = projectService.getProjectMembers(codePrefix);
    return ResponseEntity.status(HttpStatus.OK)
        .body(ApiResponse.success(HttpStatus.OK, "Member data retrieved.", response));
  }

  @PreAuthorize("@projectAuth.hasAnyRole(#codePrefix, principal.id, 'admin', 'maintainer')")
  @GetMapping("/{codePrefix}/invitations")
  public ResponseEntity<ApiResponse<List<InvitationResponse>>> getProjectInvitations(@PathVariable String codePrefix) {
    List<InvitationResponse> response = projectService.getInvitationList(codePrefix);
    return ResponseEntity.status(HttpStatus.OK)
        .body(ApiResponse.success(HttpStatus.OK, "Project invitations retrieved.", response));
  }

  @PreAuthorize("@projectAuth.hasAnyRoleAndActive(#codePrefix, principal.id, 'admin', 'maintainer')")
  @PostMapping("/{codePrefix}/invitations")
  public ResponseEntity<ApiResponse<Void>> inviteProjectMember(
      @PathVariable String codePrefix,
      @Valid @RequestBody CreateInvitationRequest invitationRequest,
      @AuthenticationPrincipal UserPrincipal userPrincipal) {
    projectService.createInvitation(invitationRequest, codePrefix, userPrincipal.getId());
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(ApiResponse.success(HttpStatus.CREATED, "Project invitation sent."));
  }

  @PreAuthorize("@projectAuth.hasAnyRoleAndActive(#codePrefix, principal.id, 'admin', 'maintainer')")
  @DeleteMapping("/{codePrefix}/invitations/{invitationId}")
  public ResponseEntity<ApiResponse<Void>> cancelProjectInvitation(
      @PathVariable String codePrefix,
      @PathVariable UUID invitationId) {
    projectService.deleteInvitation(codePrefix, invitationId);
    return ResponseEntity.status(HttpStatus.OK)
        .body(ApiResponse.success(HttpStatus.OK, "Project invitation cancelled."));
  }
}
