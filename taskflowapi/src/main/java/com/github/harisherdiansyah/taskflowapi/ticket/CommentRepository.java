package com.github.harisherdiansyah.taskflowapi.ticket;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommentRepository extends JpaRepository<Comment, UUID> {
  Optional<Comment> findByIdAndTicketId(UUID id, UUID ticketId);
}
