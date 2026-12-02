package com.monitoring.encryption;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AuditLogEncryptedPgRepository extends JpaRepository<AuditLogEncryptedPg, Long> {

    Optional<AuditLogEncryptedPg> findByLogId(Long logId);

    List<AuditLogEncryptedPg> findTop50ByOrderByCreatedAtDesc();
}