package com.monitoring.encryption;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface EncryptedValuePgRepository extends JpaRepository<EncryptedValuePg, Long> {

    @Query(value = "SELECT * FROM metric_values_encrypted_pg ORDER BY collected_at DESC LIMIT :limit", nativeQuery = true)
    List<EncryptedValuePg> findLatest(int limit);
}
