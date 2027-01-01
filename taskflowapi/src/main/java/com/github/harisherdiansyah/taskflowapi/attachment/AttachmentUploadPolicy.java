package com.github.harisherdiansyah.taskflowapi.attachment;

import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import java.net.URI;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.util.StringUtils;

/**
 * Pure domain rules and constants governing attachment upload keys,
 * scope-to-target combinations, file size limits, and MIME type whitelists.
 */
public final class AttachmentUploadPolicy {

  public static final long MAX_UPLOAD_SIZE_BYTES = 5_000_000L;
  public static final int MAX_EXTERNAL_URL_LENGTH = 2048;
  public static final Duration UPLOAD_INTENT_TTL = Duration.ofMinutes(10);
  public static final String TMP_KEY_PREFIX = "tmp/";
  public static final String FINAL_KEY_PREFIX = "attachments/";

  private static final Pattern TMP_KEY_PATTERN = Pattern.compile(
    "^tmp/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$"
  );

  private static final Map<AttachmentCategory, Set<String>> ALLOWED_MIME_TYPES =
    Map.of(
      AttachmentCategory.image,
      Set.of("image/jpeg", "image/png", "image/webp", "image/gif"),
      AttachmentCategory.document,
      Set.of(
        "application/pdf",
        "text/plain",
        "text/csv",
        "text/markdown",
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.ms-excel",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/vnd.ms-powerpoint",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation"
      ),
      AttachmentCategory.video,
      Set.of("video/mp4", "video/webm", "video/quicktime"),
      AttachmentCategory.audio,
      Set.of("audio/mpeg", "audio/wav", "audio/ogg", "audio/mp4", "audio/webm")
    );

  private AttachmentUploadPolicy() {}

  public static String generateTemporaryKey() {
    return TMP_KEY_PREFIX + UUID.randomUUID();
  }

  public static UUID parseTemporaryKeyUuid(String objectKey) {
    if (objectKey == null || !TMP_KEY_PATTERN.matcher(objectKey).matches()) {
      throw new BadRequestException("Temporary object key is invalid.");
    }
    return UUID.fromString(objectKey.substring(TMP_KEY_PREFIX.length()));
  }

  public static String toFinalKey(String temporaryKey) {
    return FINAL_KEY_PREFIX + parseTemporaryKeyUuid(temporaryKey);
  }

  public static void validateScopeTarget(
    AttachmentScope scope,
    UUID sprintId,
    UUID ticketId
  ) {
    if (scope == null) {
      throw new BadRequestException("Attachment scope is required.");
    }
    switch (scope) {
      case project -> {
        if (sprintId != null || ticketId != null) {
          throw new BadRequestException(
            "Project-scoped attachments must not specify sprintId or ticketId."
          );
        }
      }
      case sprint -> {
        if (sprintId == null || ticketId != null) {
          throw new BadRequestException(
            "Sprint-scoped attachments require sprintId and must not specify ticketId."
          );
        }
      }
      case ticket -> {
        if (ticketId == null || sprintId != null) {
          throw new BadRequestException(
            "Ticket-scoped attachments require ticketId and must not specify sprintId."
          );
        }
      }
    }
  }

  public static String normalizeAndValidateMimeType(
    AttachmentCategory category,
    String mimeType
  ) {
    if (category == null) {
      throw new BadRequestException("Attachment category is required.");
    }
    if (category == AttachmentCategory.link) {
      throw new BadRequestException(
        "Link attachments must use the link endpoint."
      );
    }
    if (!StringUtils.hasText(mimeType)) {
      throw new BadRequestException("MIME type is required.");
    }

    String normalized = mimeType.trim().toLowerCase(Locale.ROOT);
    Set<String> allowed = ALLOWED_MIME_TYPES.getOrDefault(category, Set.of());
    if (!allowed.contains(normalized)) {
      throw new BadRequestException(
        String.format(
          "MIME type '%s' is not allowed for category '%s'.",
          normalized,
          category
        )
      );
    }
    return normalized;
  }

  public static void validateFileSize(Long sizeBytes) {
    if (sizeBytes == null || sizeBytes <= 0) {
      throw new BadRequestException("File size must be greater than zero.");
    }
    if (sizeBytes > MAX_UPLOAD_SIZE_BYTES) {
      throw new BadRequestException("File size must not exceed 5 MB.");
    }
  }

  public static String normalizeAndValidateExternalUrl(String externalUrl) {
    if (!StringUtils.hasText(externalUrl)) {
      throw new BadRequestException("External URL is required.");
    }

    String trimmed = externalUrl.trim();
    if (trimmed.length() > MAX_EXTERNAL_URL_LENGTH) {
      throw new BadRequestException(
        "External URL must not exceed 2048 characters."
      );
    }

    URI uri;
    try {
      uri = URI.create(trimmed);
    } catch (IllegalArgumentException exception) {
      throw new BadRequestException("External URL is invalid.");
    }

    String scheme = uri.getScheme();
    if (
      scheme == null ||
      (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))
    ) {
      throw new BadRequestException("External URL must use http or https.");
    }

    String normalizedScheme = scheme.toLowerCase(Locale.ROOT);
    if (
      !trimmed.regionMatches(
        true,
        0,
        normalizedScheme + "://",
        0,
        normalizedScheme.length() + 3
      ) ||
      !StringUtils.hasText(uri.getHost())
    ) {
      throw new BadRequestException("External URL must include a valid host.");
    }

    return normalizedScheme + trimmed.substring(scheme.length());
  }
}
