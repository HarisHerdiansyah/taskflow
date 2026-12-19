package com.github.harisherdiansyah.taskflowapi.invitation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DuplicateResourceException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import com.github.harisherdiansyah.taskflowapi.common.service.EmailService;
import com.github.harisherdiansyah.taskflowapi.common.service.SendEmailDTO;
import com.github.harisherdiansyah.taskflowapi.invitation.dto.AcceptInvitationResponse;
import com.github.harisherdiansyah.taskflowapi.invitation.dto.CreateInvitationRequest;
import com.github.harisherdiansyah.taskflowapi.invitation.dto.InvitationInfoResponse;
import com.github.harisherdiansyah.taskflowapi.project.Project;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMember;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMemberRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRole;
import com.github.harisherdiansyah.taskflowapi.project.ProjectStatus;
import com.github.harisherdiansyah.taskflowapi.user.User;

import jakarta.persistence.EntityManager;

@ExtendWith(MockitoExtension.class)
class InvitationServiceTest {

  @Mock
  private ProjectRepository projectRepo;

  @Mock
  private ProjectMemberRepository projectMemberRepo;

  @Mock
  private InvitationRepository invitationRepo;

  @Mock
  private EntityManager entityManager;

  @Mock
  private EmailService emailService;

  @Mock
  private TransactionTemplate transactionTemplate;

  private InvitationService invitationService;

  @BeforeEach
  void setUp() {
    invitationService = new InvitationService(
        projectRepo,
        projectMemberRepo,
        invitationRepo,
        entityManager,
        emailService,
        transactionTemplate);
    ReflectionTestUtils.setField(invitationService, "frontendOrigin", "http://localhost:3000");
    ReflectionTestUtils.setField(invitationService, "invitationExpirationDays", 7L);
    lenient().when(transactionTemplate.execute(any())).thenAnswer(invocation -> {
      TransactionCallback<?> callback = invocation.getArgument(0);
      return callback.doInTransaction(null);
    });
  }

  @Test
  void createInvitation_persistsTokenAndDispatchesEmailWhenEligible() {
    UUID projectId = UUID.randomUUID();
    UUID inviterId = UUID.randomUUID();
    Project project = Project.builder().id(projectId).name("Taskflow Core").codePrefix("TFC").build();
    User inviterRef = User.builder().id(inviterId).username("harisdev").build();

    when(projectRepo.findByCodePrefix("TFC")).thenReturn(Optional.of(project));
    when(projectMemberRepo.existsByProjectIdAndUserEmailIgnoreCase(projectId, "invitee@example.com"))
        .thenReturn(false);
    when(entityManager.getReference(User.class, inviterId)).thenReturn(inviterRef);

    invitationService.createInvitation(new CreateInvitationRequest("  Invitee@Example.com "), "TFC", inviterId);

    ArgumentCaptor<ProjectInvitation> invitationCaptor = ArgumentCaptor.forClass(ProjectInvitation.class);
    verify(invitationRepo).saveAndFlush(invitationCaptor.capture());
    ProjectInvitation saved = invitationCaptor.getValue();
    assertEquals(project, saved.getProject());
    assertEquals("invitee@example.com", saved.getEmail());
    assertEquals(inviterRef, saved.getInvitedBy());
    assertEquals(InvitationStatus.pending, saved.getStatus());
    assertNotNull(saved.getInvitationToken());
    assertEquals(43, saved.getInvitationToken().length());
    assertTrue(saved.getExpiresAt().isAfter(OffsetDateTime.now().plusDays(6)));

    ArgumentCaptor<SendEmailDTO> emailCaptor = ArgumentCaptor.forClass(SendEmailDTO.class);
    verify(emailService).sendEmail(emailCaptor.capture());
    assertEquals("invitee@example.com", emailCaptor.getValue().to());
    assertTrue(emailCaptor.getValue().content().contains(
        "http://localhost:3000/invitations/" + saved.getInvitationToken()));
  }

  @Test
  void createInvitation_rejectsExistingMember() {
    UUID projectId = UUID.randomUUID();
    UUID inviterId = UUID.randomUUID();
    Project project = Project.builder().id(projectId).name("Taskflow Core").codePrefix("TFC").build();
    when(projectRepo.findByCodePrefix("TFC")).thenReturn(Optional.of(project));

    when(projectMemberRepo.existsByProjectIdAndUserEmailIgnoreCase(projectId, "member@example.com"))
        .thenReturn(true);
    assertThrows(
        DuplicateResourceException.class,
        () -> invitationService.createInvitation(new CreateInvitationRequest("member@example.com"), "TFC", inviterId));

    verify(invitationRepo, never()).saveAndFlush(any());
    verify(emailService, never()).sendEmail(any());
  }

  @Test
  void deleteInvitation_deletesWhenFoundAndThrowsNotFoundWhenMissing() {
    UUID invitationId = UUID.randomUUID();
    ProjectInvitation invitation = ProjectInvitation.builder().id(invitationId).build();

    when(invitationRepo.findByIdAndProjectCodePrefix(invitationId, "TFC"))
        .thenReturn(Optional.of(invitation))
        .thenReturn(Optional.empty());

    invitationService.deleteInvitation("TFC", invitationId);
    verify(invitationRepo).delete(invitation);

    assertThrows(DataNotFoundException.class, () -> invitationService.deleteInvitation("TFC", invitationId));
    verify(invitationRepo).delete(any());
  }

  @Test
  void createInvitation_rejectsDuplicateActivePendingInvitation() {
    UUID projectId = UUID.randomUUID();
    UUID inviterId = UUID.randomUUID();
    Project project = Project.builder().id(projectId).name("Taskflow Core").codePrefix("TFC").build();
    when(projectRepo.findByCodePrefix("TFC")).thenReturn(Optional.of(project));
    when(projectMemberRepo.existsByProjectIdAndUserEmailIgnoreCase(projectId, "pending@example.com"))
        .thenReturn(false);
    when(invitationRepo.existsByProjectIdAndEmailIgnoreCaseAndStatusAndExpiresAtAfter(
        org.mockito.ArgumentMatchers.eq(projectId),
        org.mockito.ArgumentMatchers.eq("pending@example.com"),
        org.mockito.ArgumentMatchers.eq(InvitationStatus.pending),
        any(OffsetDateTime.class)))
        .thenReturn(true);

    assertThrows(
        DuplicateResourceException.class,
        () -> invitationService.createInvitation(new CreateInvitationRequest("pending@example.com"), "TFC", inviterId));

    verify(invitationRepo, never()).saveAndFlush(any());
    verify(emailService, never()).sendEmail(any());
  }

  @Test
  void getInvitationInfo_returnsInfoOrThrowsNotFound() {
    InvitationInfoResponse info = new InvitationInfoResponse(
        "Taskflow Core", "Haris Dev", "member", "invitee@example.com", "tok-123", "Active");
    when(invitationRepo.findInvitationInfoByToken("tok-123")).thenReturn(Optional.of(info));
    when(invitationRepo.findInvitationInfoByToken("missing")).thenReturn(Optional.empty());

    assertEquals(info, invitationService.getInvitationInfo("tok-123"));
    assertThrows(DataNotFoundException.class, () -> invitationService.getInvitationInfo("missing"));
  }

  @Test
  void acceptInvitation_addsMemberDeletesInvitationAndReturnsCodePrefix() {
    UUID projectId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    Project project = Project.builder()
        .id(projectId)
        .name("Taskflow Core")
        .codePrefix("TFC")
        .status(ProjectStatus.on_going)
        .build();
    User userRef = User.builder().id(userId).email("invitee@example.com").build();
    ProjectInvitation invitation = ProjectInvitation.builder()
        .id(UUID.randomUUID())
        .project(project)
        .email("invitee@example.com")
        .invitationToken("tok-accept")
        .status(InvitationStatus.pending)
        .expiresAt(OffsetDateTime.now(ZoneOffset.UTC).plusDays(1))
        .build();

    when(invitationRepo.findByInvitationToken("tok-accept")).thenReturn(Optional.of(invitation));
    when(projectMemberRepo.existsByProjectIdAndUserId(projectId, userId)).thenReturn(false);
    when(entityManager.getReference(User.class, userId)).thenReturn(userRef);

    AcceptInvitationResponse response = invitationService.acceptInvitation(
        "tok-accept", userId, "INVITEE@example.com");

    assertEquals("TFC", response.codePrefix());
    ArgumentCaptor<ProjectMember> memberCaptor = ArgumentCaptor.forClass(ProjectMember.class);
    verify(projectMemberRepo).save(memberCaptor.capture());
    assertEquals(project, memberCaptor.getValue().getProject());
    assertEquals(userRef, memberCaptor.getValue().getUser());
    assertEquals(ProjectRole.member, memberCaptor.getValue().getRole());
    verify(invitationRepo).delete(invitation);
  }

  @Test
  void acceptInvitation_validatesEmailStatusExpirationArchiveAndMembership() {
    UUID projectId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    Project activeProject = Project.builder()
        .id(projectId)
        .codePrefix("TFC")
        .status(ProjectStatus.on_going)
        .build();
    Project archivedProject = Project.builder()
        .id(projectId)
        .codePrefix("TFC")
        .status(ProjectStatus.archived)
        .build();

    ProjectInvitation activeInvitation = ProjectInvitation.builder()
        .project(activeProject)
        .email("invitee@example.com")
        .status(InvitationStatus.pending)
        .expiresAt(OffsetDateTime.now(ZoneOffset.UTC).plusDays(1))
        .build();
    when(invitationRepo.findByInvitationToken("tok-wrong")).thenReturn(Optional.of(activeInvitation));
    assertThrows(
        ForbiddenException.class,
        () -> invitationService.acceptInvitation("tok-wrong", userId, "other@example.com"));

    ProjectInvitation declinedInvitation = ProjectInvitation.builder()
        .project(activeProject)
        .email("invitee@example.com")
        .status(InvitationStatus.declined)
        .expiresAt(OffsetDateTime.now(ZoneOffset.UTC).plusDays(1))
        .build();
    when(invitationRepo.findByInvitationToken("tok-declined")).thenReturn(Optional.of(declinedInvitation));
    assertThrows(
        BadRequestException.class,
        () -> invitationService.acceptInvitation("tok-declined", userId, "invitee@example.com"));

    ProjectInvitation expiredInvitation = ProjectInvitation.builder()
        .project(activeProject)
        .email("invitee@example.com")
        .status(InvitationStatus.pending)
        .expiresAt(OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(1))
        .build();
    when(invitationRepo.findByInvitationToken("tok-expired")).thenReturn(Optional.of(expiredInvitation));
    assertThrows(
        BadRequestException.class,
        () -> invitationService.acceptInvitation("tok-expired", userId, "invitee@example.com"));

    ProjectInvitation archivedInvitation = ProjectInvitation.builder()
        .project(archivedProject)
        .email("invitee@example.com")
        .status(InvitationStatus.pending)
        .expiresAt(OffsetDateTime.now(ZoneOffset.UTC).plusDays(1))
        .build();
    when(invitationRepo.findByInvitationToken("tok-archived")).thenReturn(Optional.of(archivedInvitation));
    assertThrows(
        ForbiddenException.class,
        () -> invitationService.acceptInvitation("tok-archived", userId, "invitee@example.com"));

    when(invitationRepo.findByInvitationToken("tok-member")).thenReturn(Optional.of(activeInvitation));
    when(projectMemberRepo.existsByProjectIdAndUserId(projectId, userId)).thenReturn(true);
    assertThrows(
        DuplicateResourceException.class,
        () -> invitationService.acceptInvitation("tok-member", userId, "invitee@example.com"));

    verify(projectMemberRepo, never()).save(any());
    verify(invitationRepo, never()).delete(any());
  }

  @Test
  void declineInvitation_marksDeclinedWithoutDeletingAndValidatesState() {
    ProjectInvitation active = ProjectInvitation.builder()
        .email("invitee@example.com")
        .status(InvitationStatus.pending)
        .expiresAt(OffsetDateTime.now(ZoneOffset.UTC).plusDays(1))
        .build();
    when(invitationRepo.findByInvitationToken("tok-active")).thenReturn(Optional.of(active));

    invitationService.declineInvitation("tok-active", "invitee@example.com");

    assertEquals(InvitationStatus.declined, active.getStatus());
    verify(invitationRepo).save(active);
    verify(invitationRepo, never()).delete(any());

    assertThrows(
        BadRequestException.class,
        () -> invitationService.declineInvitation("tok-active", "invitee@example.com"));
    assertThrows(
        ForbiddenException.class,
        () -> invitationService.declineInvitation("tok-active", "stranger@example.com"));
  }
}
