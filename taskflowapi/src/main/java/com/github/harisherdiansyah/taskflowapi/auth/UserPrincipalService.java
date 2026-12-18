package com.github.harisherdiansyah.taskflowapi.auth;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.github.harisherdiansyah.taskflowapi.user.User;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UserPrincipalService implements UserDetailsService {
  private final AuthenticationRepository authRepo;

  /**
   * Loads the Spring Security {@link UserPrincipal} by email address (used as
   * the login identifier).
   */
  @Override
  public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
    try {
      User user = authRepo.findByEmail(username)
          .orElseThrow(() -> new UsernameNotFoundException(username));

      UserDetails userPrincipal = UserPrincipal.builder()
          .id(user.getId())
          .username(user.getUsername())
          .email(user.getEmail())
          .password(user.getPassword())
          .isVerified(user.isVerified())
          .build();

      return userPrincipal;
    } catch (Exception ex) {
      throw new UsernameNotFoundException(String.format("%s not found.", username));
    }
  }

}
