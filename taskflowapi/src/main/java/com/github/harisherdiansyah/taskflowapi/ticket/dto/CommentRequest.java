package com.github.harisherdiansyah.taskflowapi.ticket.dto;

import jakarta.validation.constraints.NotBlank;

public record CommentRequest(
  @NotBlank(message = "Comment cannot be blank") String comment
) {}
