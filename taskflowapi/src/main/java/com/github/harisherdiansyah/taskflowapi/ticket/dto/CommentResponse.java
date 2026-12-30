package com.github.harisherdiansyah.taskflowapi.ticket.dto;

import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonInclude;
import org.jspecify.annotations.Nullable;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CommentResponse(
  @NotNull UUID id,
  @NotNull String ticketCode,
  @Nullable UUID senderId,
  @NotNull String senderName,
  @NotNull String content,
  @NotNull boolean isEdited,
  @NotNull OffsetDateTime createdAt,
  @NotNull OffsetDateTime updatedAt
) {

}
