package com.github.harisherdiansyah.taskflowapi.attachment;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AttachmentRepository extends JpaRepository<Attachment, UUID> {
  Optional<Attachment> findByObjectKey(String objectKey);
}
