package com.github.harisherdiansyah.taskflowapi.attachment;

import com.github.harisherdiansyah.taskflowapi.attachment.dto.AttachmentResponse;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.ConfirmAttachmentUploadRequest;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.CreateAttachmentLinkRequest;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.CreateAttachmentUploadUrlRequest;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.UploadUrlResponse;
import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;
import com.github.harisherdiansyah.taskflowapi.common.util.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/attachments")
@RequiredArgsConstructor
public class AttachmentController {

  private final AttachmentService attachmentService;
  private final AttachmentConfirmationService confirmationService;

  @PreAuthorize(
    "@projectAuth.isMemberAndActive(#request.codePrefix, principal.id)"
  )
  @PostMapping("/upload-url")
  public ResponseEntity<ApiResponse<UploadUrlResponse>> createUploadUrl(
    @Valid @RequestBody CreateAttachmentUploadUrlRequest request,
    @AuthenticationPrincipal UserPrincipal userPrincipal
  ) {
    UploadUrlResponse response = attachmentService.createUploadUrl(
      userPrincipal.getId(),
      request
    );
    return ResponseEntity.ok(
      ApiResponse.success(HttpStatus.OK, "Upload URL created.", response)
    );
  }

  @PreAuthorize("isAuthenticated()")
  @PostMapping("/upload-confirmation")
  public ResponseEntity<ApiResponse<AttachmentResponse>> confirmUpload(
    @Valid @RequestBody ConfirmAttachmentUploadRequest request,
    @AuthenticationPrincipal UserPrincipal userPrincipal
  ) {
    AttachmentConfirmationResult result = confirmationService.confirmUpload(
      userPrincipal.getId(),
      request
    );
    HttpStatus status = result.created()
      ? HttpStatus.CREATED
      : HttpStatus.OK;
    String message = result.created()
      ? "Attachment upload confirmed."
      : "Attachment upload already confirmed.";
    return ResponseEntity.status(status).body(
      ApiResponse.success(status, message, result.attachment())
    );
  }

  @PreAuthorize(
    "@projectAuth.isMemberAndActive(#request.codePrefix, principal.id)"
  )
  @PostMapping("/link")
  public ResponseEntity<ApiResponse<AttachmentResponse>> createLink(
    @Valid @RequestBody CreateAttachmentLinkRequest request,
    HttpServletRequest httpRequest) {
    return notImplemented(httpRequest);
  }

  private <T> ResponseEntity<ApiResponse<T>> notImplemented(
    HttpServletRequest request
  ) {
    HttpStatus status = HttpStatus.NOT_IMPLEMENTED;
    ApiResponse<T> response = ApiResponse.<T>builder()
      .success(false)
      .status(status.value())
      .message("Attachment endpoint is not implemented yet.")
      .path(request.getRequestURI())
      .build();
    return ResponseEntity.status(status).body(response);
  }
}
