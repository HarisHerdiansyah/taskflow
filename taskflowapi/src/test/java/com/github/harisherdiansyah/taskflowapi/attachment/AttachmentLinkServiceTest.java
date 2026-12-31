package com.github.harisherdiansyah.taskflowapi.attachment;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.github.harisherdiansyah.taskflowapi.attachment.dto.CreateAttachmentLinkRequest;
import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AttachmentLinkServiceTest {

  @Test
  void rejectsUnsupportedScopeBeforePersisting() {
    AttachmentPersistenceService persistenceService = mock(
      AttachmentPersistenceService.class
    );
    AttachmentLinkService service = new AttachmentLinkService(
      persistenceService
    );

    assertThrows(
      BadRequestException.class,
      () ->
        service.createLink(
          UUID.randomUUID(),
          new CreateAttachmentLinkRequest(
            "TF",
            AttachmentScope.project,
            UUID.randomUUID(),
            "Specification",
            "https://example.com/spec"
          )
        )
    );
    verifyNoInteractions(persistenceService);
  }
}
