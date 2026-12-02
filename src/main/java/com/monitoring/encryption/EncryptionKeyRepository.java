package com.monitoring.encryption;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EncryptionKeyRepository extends JpaRepository<EncryptionKeyEntity, Long> {
    Optional<EncryptionKeyEntity> findByType(EncryptionType type);
    boolean existsByType(EncryptionType type);
}
