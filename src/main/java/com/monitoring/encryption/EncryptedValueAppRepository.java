package com.monitoring.encryption;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface EncryptedValueAppRepository extends JpaRepository<EncryptedValueApp, Long> {

    @Query(value = "SELECT * FROM metric_values_encrypted_app ORDER BY collected_at DESC LIMIT :limit", nativeQuery = true)
    List<EncryptedValueApp> findLatest(int limit);
}
