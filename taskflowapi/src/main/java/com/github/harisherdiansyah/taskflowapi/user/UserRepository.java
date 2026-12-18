package com.github.harisherdiansyah.taskflowapi.user;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {
  boolean existsByUsernameAndIdNot(String username, UUID id);
}
