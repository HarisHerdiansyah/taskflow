package com.github.harisherdiansyah.taskflowapi.user;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseCookie;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.github.harisherdiansyah.taskflowapi.auth.AuthenticationService;
import com.github.harisherdiansyah.taskflowapi.auth.dto.ActiveSessionResponse;
import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DuplicateResourceException;
import com.github.harisherdiansyah.taskflowapi.user.dto.ChangePasswordRequest;
import com.github.harisherdiansyah.taskflowapi.user.dto.UpdateProfileRequest;
import com.github.harisherdiansyah.taskflowapi.user.dto.UserProfileResponse;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UserService {
  private final UserRepository userRepo;
  private final PasswordEncoder passwordEncoder;
  private final AuthenticationService authService;

  /** Returns the profile details of the user matching {@code userId}. */
  @Transactional(readOnly = true)
  public UserProfileResponse getProfile(UUID userId) {
    User user = findUserOrThrow(userId);
    return toProfileResponse(user);
  }

  /**
   * Updates editable personal details ({@code firstName}, {@code lastName},
   * {@code username}) after verifying username uniqueness.
   */
  @Transactional
  public UserProfileResponse updateProfile(UUID userId, UpdateProfileRequest request) {
    String username = request.username().trim();
    if (userRepo.existsByUsernameAndIdNot(username, userId)) {
      throw new DuplicateResourceException("Username is already taken.");
    }

    User user = findUserOrThrow(userId);
    user.setFirstName(request.firstName().trim());
    user.setLastName(request.lastName().trim());
    user.setUsername(username);

    User saved = userRepo.save(user);
    return toProfileResponse(saved);
  }

  /**
   * Verifies the user's current password, saves the new hashed password,
   * revokes all active sessions, and returns an expired refresh cookie.
   */
  @Transactional
  public ResponseCookie changePassword(UUID userId, ChangePasswordRequest request) {
    User user = findUserOrThrow(userId);
    if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
      throw new BadRequestException("Current password is incorrect.");
    }

    user.setPassword(passwordEncoder.encode(request.newPassword()));
    userRepo.save(user);

    authService.revokeAllSessions(userId);
    return authService.buildClearedRefreshCookie();
  }

  /** Lists all active device sessions belonging to {@code userId}. */
  public List<ActiveSessionResponse> getActiveSessions(UUID userId, String currentRefreshToken) {
    return authService.getActiveSessions(userId, currentRefreshToken);
  }

  /** Revokes one active session belonging to {@code userId}. */
  public void revokeSession(UUID userId, String sessionId) {
    authService.revokeSession(userId, sessionId);
  }

  /**
   * Revokes every active session belonging to {@code userId} and returns an
   * expired refresh cookie.
   */
  public ResponseCookie revokeAllSessions(UUID userId) {
    authService.revokeAllSessions(userId);
    return authService.buildClearedRefreshCookie();
  }

  /** Finds a user by ID or throws {@link DataNotFoundException}. */
  private User findUserOrThrow(UUID userId) {
    return userRepo.findById(userId)
        .orElseThrow(() -> new DataNotFoundException("User not found."));
  }

  /** Maps a {@link User} entity to {@link UserProfileResponse}. */
  private UserProfileResponse toProfileResponse(User user) {
    return new UserProfileResponse(
        user.getId(),
        user.getUsername(),
        user.getEmail(),
        user.getFirstName(),
        user.getLastName(),
        user.isVerified(),
        user.getCreatedAt());
  }
}
