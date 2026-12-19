package com.github.harisherdiansyah.taskflowapi.invitation;

import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DuplicateResourceException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import com.github.harisherdiansyah.taskflowapi.common.service.EmailService;
import com.github.harisherdiansyah.taskflowapi.common.service.EmailTemplates;
import com.github.harisherdiansyah.taskflowapi.common.service.SendEmailDTO;
import com.github.harisherdiansyah.taskflowapi.invitation.dto.AcceptInvitationResponse;
import com.github.harisherdiansyah.taskflowapi.invitation.dto.CreateInvitationRequest;
import com.github.harisherdiansyah.taskflowapi.invitation.dto.InvitationInfoResponse;
import com.github.harisherdiansyah.taskflowapi.invitation.dto.InvitationResponse;
import com.github.harisherdiansyah.taskflowapi.project.Project;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMember;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMemberRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRole;
import com.github.harisherdiansyah.taskflowapi.user.User;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;

/**
 * Handles project invitation listing, creation, email dispatch, and
 * cancellation.
 */
@Service
@RequiredArgsConstructor
public class InvitationService {
  private static final SecureRandom SECURE_RANDOM = new SecureRandom();

  @Value("${app.frontend-origin:http://localhost:3000}")
  private String frontendOrigin = "http://localhost:3000";

  @Value("${app.project.invitation-expiration-days:7}")
  private long invitationExpirationDays = 7;

  private final ProjectRepository projectRepo;
  private final ProjectMemberRepository projectMemberRepo;
  private final InvitationRepository invitationRepo;
  private final EntityManager entityManager;
  private final EmailService emailService;
  private final TransactionTemplate transactionTemplate;

  private record InvitationDispatch(String email, String projectName, String token) {
  }

  /**
   * Returns all invitations for the project matching {@code codePrefix} with
   * computed status ({@code Declined}, {@code Active}, or {@code Expired}).
   */
  @Transactional(readOnly = true)
  public List<InvitationResponse> getInvitationList(String codePrefix) {
    return invitationRepo.findProjectInvitationsByCodePrefix(codePrefix);
  }

  /**
   * Validates and persists a project invitation in a committed transaction, then
   * dispatches an asynchronous invitation email pointing to
   * {@code /invitations/{token}}.
   */
  public void createInvitation(
      CreateInvitationRequest invitationRequest, String codePrefix, UUID userId) {
    InvitationDispatch dispatch = transactionTemplate.execute(
        status -> saveInvitation(invitationRequest, codePrefix, userId));
    if (dispatch != null) {
      sendInvitationEmail(dispatch);
    }
  }

  /** Deletes a project invitation scoped to {@code codePrefix}. */
  @Transactional
  public void deleteInvitation(String codePrefix, UUID invitationId) {
    ProjectInvitation invitation = invitationRepo.findByIdAndProjectCodePrefix(invitationId, codePrefix)
        .orElseThrow(() -> new DataNotFoundException("Invitation not found."));
    invitationRepo.delete(invitation);
  }

  /**
   * Returns public invitation details for {@code token}, including computed
   * status ({@code Declined}, {@code Active}, or {@code Expired}).
   */
  @Transactional(readOnly = true)
  public InvitationInfoResponse getInvitationInfo(String token) {
    return invitationRepo.findInvitationInfoByToken(token)
        .orElseThrow(() -> new DataNotFoundException("Invitation not found."));
  }

  /**
   * Accepts an active invitation for the authenticated user, adds them as a
   * project {@code member}, deletes the invitation row, and returns the
   * project's {@code codePrefix}.
   */
  @Transactional
  public AcceptInvitationResponse acceptInvitation(String token, UUID userId, String userEmail) {
    ProjectInvitation invitation = loadAndValidateActionableInvitation(token, userEmail);
    Project project = invitation.getProject();

    if (project.isArchived()) {
      throw new ForbiddenException("Project is archived and cannot accept new members.");
    }
    if (projectMemberRepo.existsByProjectIdAndUserId(project.getId(), userId)) {
      throw new DuplicateResourceException("User is already a member of this project.");
    }

    User userRef = entityManager.getReference(User.class, userId);
    ProjectMember member = ProjectMember.builder()
        .project(project)
        .user(userRef)
        .role(ProjectRole.member)
        .build();
    projectMemberRepo.save(member);
    invitationRepo.delete(invitation);

    return new AcceptInvitationResponse(project.getCodePrefix());
  }

  /**
   * Declines an active invitation for the authenticated user by setting its
   * status to {@code declined} while retaining the row for admin visibility.
   */
  @Transactional
  public void declineInvitation(String token, String userEmail) {
    ProjectInvitation invitation = loadAndValidateActionableInvitation(token, userEmail);
    invitation.setStatus(InvitationStatus.declined);
    invitationRepo.save(invitation);
  }

  /**
   * Loads an invitation by token and verifies that it belongs to
   * {@code userEmail}, has not been declined, and has not expired.
   */
  private ProjectInvitation loadAndValidateActionableInvitation(String token, String userEmail) {
    ProjectInvitation invitation = invitationRepo.findByInvitationToken(token)
        .orElseThrow(() -> new DataNotFoundException("Invitation not found."));

    if (!invitation.getEmail().equalsIgnoreCase(userEmail)) {
      throw new ForbiddenException("This invitation does not belong to your account.");
    }
    if (invitation.getStatus() == InvitationStatus.declined) {
      throw new BadRequestException("Invitation has already been declined.");
    }
    if (!invitation.getExpiresAt().isAfter(OffsetDateTime.now(ZoneOffset.UTC))) {
      throw new BadRequestException("Invitation has expired.");
    }

    return invitation;
  }

  /**
   * Persists a new pending invitation row after verifying the target project
   * exists, the invitee is not already a project member, and no active pending
   * invitation already exists for the email.
   */
  private InvitationDispatch saveInvitation(
      CreateInvitationRequest invitationRequest, String codePrefix, UUID userId) {
    Project project = projectRepo.findByCodePrefix(codePrefix)
        .orElseThrow(() -> new DataNotFoundException(String.format("Project (%s) not found.", codePrefix)));
    String normalizedEmail = invitationRequest.email().trim().toLowerCase(Locale.ROOT);

    if (projectMemberRepo.existsByProjectIdAndUserEmailIgnoreCase(project.getId(), normalizedEmail)) {
      throw new DuplicateResourceException("User is already a member of this project.");
    }

    OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
    if (invitationRepo.existsByProjectIdAndEmailIgnoreCaseAndStatusAndExpiresAtAfter(
        project.getId(), normalizedEmail, InvitationStatus.pending, now)) {
      throw new DuplicateResourceException("An active invitation already exists for this email.");
    }

    User inviterRef = entityManager.getReference(User.class, userId);
    String token = generateInvitationToken();
    ProjectInvitation invitation = ProjectInvitation.builder()
        .project(project)
        .invitationToken(token)
        .email(normalizedEmail)
        .invitedBy(inviterRef)
        .status(InvitationStatus.pending)
        .expiresAt(now.plusDays(invitationExpirationDays))
        .build();
    invitationRepo.saveAndFlush(invitation);

    return new InvitationDispatch(normalizedEmail, project.getName(), token);
  }

  /** Generates a URL-safe Base64 token backed by 32 random bytes. */
  private String generateInvitationToken() {
    byte[] bytes = new byte[32];
    SECURE_RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  /** Renders and dispatches the invitation email asynchronously. */
  private void sendInvitationEmail(InvitationDispatch dispatch) {
    String invitationLink = String.format("%s/invitations/%s", frontendOrigin, dispatch.token());
    String htmlContent = EmailTemplates.renderActionEmail(
        "You're invited to join " + dispatch.projectName(),
        String.format(
            "You have been invited to collaborate on %s in Taskflow. This invitation will expire in %d days.",
            dispatch.projectName(),
            invitationExpirationDays),
        "View Invitation",
        invitationLink);

    emailService.sendEmail(new SendEmailDTO(
        dispatch.email(),
        "Project Invitation: " + dispatch.projectName(),
        htmlContent));
  }
}
