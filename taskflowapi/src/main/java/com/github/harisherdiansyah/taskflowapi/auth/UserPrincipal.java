package com.github.harisherdiansyah.taskflowapi.auth;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import lombok.Builder;
import lombok.RequiredArgsConstructor;

@Builder
@RequiredArgsConstructor
public class UserPrincipal implements UserDetails {
  private final UUID id;
  private final String username;
  private final String email;
  private final String password;
  private final boolean isVerified;
  private final String sessionId;

  @Override
  public Collection<? extends GrantedAuthority> getAuthorities() {
    return List.of();
  }

  public UUID getId() {
    return id;
  }

  public String getSessionId() {
    return sessionId;
  }

  @Override
  public @Nullable String getPassword() {
    return password;
  }

  @Override
  public String getUsername() {
    return username;
  }

  public String getEmail() {
    return email;
  }

  @Override
  public boolean isEnabled() {
    return isVerified;
  }
}
