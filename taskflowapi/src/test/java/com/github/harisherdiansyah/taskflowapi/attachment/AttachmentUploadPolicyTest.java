package com.github.harisherdiansyah.taskflowapi.attachment;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AttachmentUploadPolicyTest {

  @Test
  void generatesParsesAndPromotesTemporaryKeys() {
    String temporaryKey = AttachmentUploadPolicy.generateTemporaryKey();
    assertTrue(temporaryKey.startsWith(AttachmentUploadPolicy.TMP_KEY_PREFIX));

    UUID id = AttachmentUploadPolicy.parseTemporaryKeyUuid(temporaryKey);
    assertEquals(
      AttachmentUploadPolicy.FINAL_KEY_PREFIX + id,
      AttachmentUploadPolicy.toFinalKey(temporaryKey)
    );
  }

  @Test
  void rejectsInvalidOrTraversalTemporaryKeys() {
    assertThrows(
      BadRequestException.class,
      () -> AttachmentUploadPolicy.parseTemporaryKeyUuid(null)
    );
    assertThrows(
      BadRequestException.class,
      () -> AttachmentUploadPolicy.parseTemporaryKeyUuid("tmp/../../secret")
    );
    assertThrows(
      BadRequestException.class,
      () ->
        AttachmentUploadPolicy.parseTemporaryKeyUuid(
          "attachments/" + UUID.randomUUID()
        )
    );
  }

  @Test
  void validatesScopeAndTargetCombinations() {
    UUID sprintId = UUID.randomUUID();
    UUID ticketId = UUID.randomUUID();

    assertDoesNotThrow(() ->
      AttachmentUploadPolicy.validateScopeTarget(
        AttachmentScope.project,
        null,
        null
      )
    );
    assertDoesNotThrow(() ->
      AttachmentUploadPolicy.validateScopeTarget(
        AttachmentScope.sprint,
        sprintId,
        null
      )
    );
    assertDoesNotThrow(() ->
      AttachmentUploadPolicy.validateScopeTarget(
        AttachmentScope.ticket,
        null,
        ticketId
      )
    );

    assertThrows(
      BadRequestException.class,
      () ->
        AttachmentUploadPolicy.validateScopeTarget(
          AttachmentScope.project,
          sprintId,
          null
        )
    );
    assertThrows(
      BadRequestException.class,
      () ->
        AttachmentUploadPolicy.validateScopeTarget(
          AttachmentScope.project,
          null,
          ticketId
        )
    );
    assertThrows(
      BadRequestException.class,
      () ->
        AttachmentUploadPolicy.validateScopeTarget(
          AttachmentScope.sprint,
          null,
          null
        )
    );
    assertThrows(
      BadRequestException.class,
      () ->
        AttachmentUploadPolicy.validateScopeTarget(
          AttachmentScope.sprint,
          sprintId,
          ticketId
        )
    );
    assertThrows(
      BadRequestException.class,
      () ->
        AttachmentUploadPolicy.validateScopeTarget(
          AttachmentScope.ticket,
          null,
          null
        )
    );
    assertThrows(
      BadRequestException.class,
      () ->
        AttachmentUploadPolicy.validateScopeTarget(
          AttachmentScope.ticket,
          sprintId,
          ticketId
        )
    );
  }

  @Test
  void normalizesAndValidatesWhitelistedMimeTypes() {
    assertEquals(
      "image/webp",
      AttachmentUploadPolicy.normalizeAndValidateMimeType(
        AttachmentCategory.image,
        "  IMAGE/WEBP "
      )
    );
    assertEquals(
      "application/pdf",
      AttachmentUploadPolicy.normalizeAndValidateMimeType(
        AttachmentCategory.document,
        "application/pdf"
      )
    );
    assertEquals(
      "video/mp4",
      AttachmentUploadPolicy.normalizeAndValidateMimeType(
        AttachmentCategory.video,
        "video/mp4"
      )
    );
    assertEquals(
      "audio/mpeg",
      AttachmentUploadPolicy.normalizeAndValidateMimeType(
        AttachmentCategory.audio,
        "audio/mpeg"
      )
    );

    assertThrows(
      BadRequestException.class,
      () ->
        AttachmentUploadPolicy.normalizeAndValidateMimeType(
          AttachmentCategory.link,
          "text/plain"
        )
    );
    assertThrows(
      BadRequestException.class,
      () ->
        AttachmentUploadPolicy.normalizeAndValidateMimeType(
          AttachmentCategory.image,
          "image/svg+xml"
        )
    );
    assertThrows(
      BadRequestException.class,
      () ->
        AttachmentUploadPolicy.normalizeAndValidateMimeType(
          AttachmentCategory.document,
          "text/html"
        )
    );
    assertThrows(
      BadRequestException.class,
      () ->
        AttachmentUploadPolicy.normalizeAndValidateMimeType(
          AttachmentCategory.image,
          "application/pdf"
        )
    );
  }

  @Test
  void validatesFileSizeBounds() {
    assertDoesNotThrow(() -> AttachmentUploadPolicy.validateFileSize(1L));
    assertDoesNotThrow(() ->
      AttachmentUploadPolicy.validateFileSize(
        AttachmentUploadPolicy.MAX_UPLOAD_SIZE_BYTES
      )
    );

    assertThrows(
      BadRequestException.class,
      () -> AttachmentUploadPolicy.validateFileSize(null)
    );
    assertThrows(
      BadRequestException.class,
      () -> AttachmentUploadPolicy.validateFileSize(0L)
    );
    assertThrows(
      BadRequestException.class,
      () -> AttachmentUploadPolicy.validateFileSize(-10L)
    );
    assertThrows(
      BadRequestException.class,
      () ->
        AttachmentUploadPolicy.validateFileSize(
          AttachmentUploadPolicy.MAX_UPLOAD_SIZE_BYTES + 1
        )
    );
  }

  @Test
  void normalizesAndValidatesExternalUrls() {
    assertEquals(
      "https://Example.com/Docs/Spec?v=2#section",
      AttachmentUploadPolicy.normalizeAndValidateExternalUrl(
        "  HTTPS://Example.com/Docs/Spec?v=2#section  "
      )
    );
    assertEquals(
      "http://localhost:8080/design",
      AttachmentUploadPolicy.normalizeAndValidateExternalUrl(
        "HTTP://localhost:8080/design"
      )
    );

    assertThrows(
      BadRequestException.class,
      () -> AttachmentUploadPolicy.normalizeAndValidateExternalUrl(null)
    );
    assertThrows(
      BadRequestException.class,
      () -> AttachmentUploadPolicy.normalizeAndValidateExternalUrl("   ")
    );
    assertThrows(
      BadRequestException.class,
      () ->
        AttachmentUploadPolicy.normalizeAndValidateExternalUrl(
          "https://example.com/" +
            "a".repeat(AttachmentUploadPolicy.MAX_EXTERNAL_URL_LENGTH)
        )
    );
    assertThrows(
      BadRequestException.class,
      () ->
        AttachmentUploadPolicy.normalizeAndValidateExternalUrl(
          "https://example.com/has space"
        )
    );
    assertThrows(
      BadRequestException.class,
      () ->
        AttachmentUploadPolicy.normalizeAndValidateExternalUrl(
          "javascript:alert(1)"
        )
    );
    assertThrows(
      BadRequestException.class,
      () ->
        AttachmentUploadPolicy.normalizeAndValidateExternalUrl(
          "ftp://example.com/archive.zip"
        )
    );
    assertThrows(
      BadRequestException.class,
      () -> AttachmentUploadPolicy.normalizeAndValidateExternalUrl("https://")
    );
    assertThrows(
      BadRequestException.class,
      () ->
        AttachmentUploadPolicy.normalizeAndValidateExternalUrl("https:///path")
    );
    assertThrows(
      BadRequestException.class,
      () ->
        AttachmentUploadPolicy.normalizeAndValidateExternalUrl(
          "https:example.com"
        )
    );
  }
}
