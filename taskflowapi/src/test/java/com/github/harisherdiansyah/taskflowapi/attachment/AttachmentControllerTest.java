package com.github.harisherdiansyah.taskflowapi.attachment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.github.harisherdiansyah.taskflowapi.attachment.dto.AttachmentResponse;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.ConfirmAttachmentUploadRequest;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.CreateAttachmentLinkRequest;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.CreateAttachmentUploadUrlRequest;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.UploadUrlResponse;
import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class AttachmentControllerTest {

  @Mock
  private AttachmentService attachmentService;

  @Test
  void createUploadUrlReturnsOk() {
    UUID userId = UUID.randomUUID();
    UserPrincipal userPrincipal = UserPrincipal.builder().id(userId).build();
    CreateAttachmentUploadUrlRequest request =
      new CreateAttachmentUploadUrlRequest(
        "TF",
        AttachmentScope.project,
        null,
        null,
        AttachmentCategory.document,
        "SRS v1",
        "application/pdf",
        4_096L
      );
    UploadUrlResponse response = new UploadUrlResponse(
      "https://storage.example/upload",
      "tmp/" + UUID.randomUUID(),
      OffsetDateTime.now().plusMinutes(10),
      Map.of("Content-Type", "application/pdf")
    );
    when(attachmentService.createUploadUrl(userId, request)).thenReturn(
      response
    );

    AttachmentController controller = new AttachmentController(
      attachmentService
    );

    assertEquals(
      HttpStatus.OK,
      controller.createUploadUrl(request, userPrincipal).getStatusCode()
    );
    verify(attachmentService).createUploadUrl(userId, request);
  }

  @Test
  void confirmUploadReturnsCreatedForNewAndOkForIdempotentRetry() {
    UUID userId = UUID.randomUUID();
    String objectKey = "tmp/" + UUID.randomUUID();
    ConfirmAttachmentUploadRequest request =
      new ConfirmAttachmentUploadRequest(objectKey);
    UserPrincipal userPrincipal = UserPrincipal.builder().id(userId).build();
    AttachmentResponse response = new AttachmentResponse(
      UUID.randomUUID(),
      UUID.randomUUID(),
      null,
      UUID.randomUUID(),
      AttachmentScope.ticket,
      AttachmentCategory.image,
      "Screenshot",
      "attachments/" + UUID.randomUUID(),
      null,
      "image/webp",
      1_024L,
      OffsetDateTime.now()
    );
    when(attachmentService.confirmUpload(userId, request)).thenReturn(
      new AttachmentConfirmationResult(response, true),
      new AttachmentConfirmationResult(response, false)
    );

    AttachmentController controller = new AttachmentController(
      attachmentService
    );

    assertEquals(
      HttpStatus.CREATED,
      controller.confirmUpload(request, userPrincipal).getStatusCode()
    );
    assertEquals(
      HttpStatus.OK,
      controller.confirmUpload(request, userPrincipal).getStatusCode()
    );
    verify(attachmentService, times(2)).confirmUpload(userId, request);
  }

  @Test
  void createLinkReturnsCreated() {
    UUID userId = UUID.randomUUID();
    UserPrincipal userPrincipal = UserPrincipal.builder().id(userId).build();
    CreateAttachmentLinkRequest request = new CreateAttachmentLinkRequest(
      "TF",
      AttachmentScope.project,
      null,
      null,
      "Architecture Wiki",
      "https://example.com/wiki"
    );
    AttachmentResponse response = new AttachmentResponse(
      UUID.randomUUID(),
      UUID.randomUUID(),
      null,
      null,
      AttachmentScope.project,
      AttachmentCategory.link,
      "Architecture Wiki",
      null,
      "https://example.com/wiki",
      null,
      null,
      OffsetDateTime.now()
    );
    when(attachmentService.createLink(userId, request)).thenReturn(response);

    AttachmentController controller = new AttachmentController(
      attachmentService
    );

    assertEquals(
      HttpStatus.CREATED,
      controller.createLink(request, userPrincipal).getStatusCode()
    );
    verify(attachmentService).createLink(userId, request);
  }
}
