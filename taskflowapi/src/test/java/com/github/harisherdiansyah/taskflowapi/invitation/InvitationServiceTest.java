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

import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DuplicateResourceException;
import com.github.harisherdiansyah.taskflowapi.common.service.EmailService;
import com.github.harisherdiansyah.taskflowapi.common.service.SendEmailDTO;
import com.github.harisherdiansyah.taskflowapi.invitation.dto.CreateInvitationRequest;
import com.github.harisherdiansyah.taskflowapi.project.Project;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMemberRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRepository;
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
}
