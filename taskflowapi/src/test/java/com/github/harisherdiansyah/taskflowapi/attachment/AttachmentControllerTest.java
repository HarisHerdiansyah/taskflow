package com.github.harisherdiansyah.taskflowapi.attachment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.github.harisherdiansyah.taskflowapi.attachment.dto.AttachmentResponse;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.ConfirmAttachmentUploadRequest;
import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;
import java.time.OffsetDateTime;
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

  @Mock
  private AttachmentConfirmationService confirmationService;

  @Test
  void confirmationUsesCreatedForNewAndOkForIdempotentRetry() {
    UUID userId = UUID.randomUUID();
    String objectKey = "tmp/" + UUID.randomUUID();
    ConfirmAttachmentUploadRequest request =
      new ConfirmAttachmentUploadRequest(objectKey);
    UserPrincipal userPrincipal = UserPrincipal.builder().id(userId).build();
    AttachmentResponse response = new AttachmentResponse(
      UUID.randomUUID(),
      UUID.randomUUID(),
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
    when(confirmationService.confirmUpload(userId, request)).thenReturn(
      new AttachmentConfirmationResult(response, true),
      new AttachmentConfirmationResult(response, false)
    );

    AttachmentController controller = new AttachmentController(
      attachmentService,
      confirmationService
    );

    assertEquals(
      HttpStatus.CREATED,
      controller.confirmUpload(request, userPrincipal).getStatusCode()
    );
    assertEquals(
      HttpStatus.OK,
      controller.confirmUpload(request, userPrincipal).getStatusCode()
    );
    verify(confirmationService, org.mockito.Mockito.times(2)).confirmUpload(
      userId,
      request
    );
  }
}
