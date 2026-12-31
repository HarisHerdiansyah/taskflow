package com.github.harisherdiansyah.taskflowapi.attachment;

import com.github.harisherdiansyah.taskflowapi.attachment.dto.AttachmentResponse;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.CreateAttachmentLinkRequest;
import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AttachmentLinkService {

  private final AttachmentPersistenceService attachmentPersistenceService;

  public AttachmentResponse createLink(
    UUID userId,
    CreateAttachmentLinkRequest request
  ) {
    if (request.attachmentScope() != AttachmentScope.ticket) {
      throw new BadRequestException(
        "Only ticket-scoped attachments are currently supported."
      );
    }
    return attachmentPersistenceService.createLinkAttachment(userId, request);
  }
}
