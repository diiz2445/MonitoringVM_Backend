package com.monitoring.encryption;

import com.monitoring.audit.AuditService;
import com.monitoring.common.ApiException;
import com.monitoring.encryption.dto.EncryptedValueResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class PgcryptoEncryptionService {

    private final EncryptionKeyService keyService;
    private final EncryptedValuePgRepository repository;
    private final JdbcTemplate jdbcTemplate;
    private final AuditService auditService;

    private void ensurePgcrypto() {
        // Check presence explicitly so genuine connection errors are not masked as "create extension".
        Integer count;
        try {
            count = jdbcTemplate.queryForObject(
                    "SELECT count(*) FROM pg_extension WHERE extname = 'pgcrypto'", Integer.class);
        } catch (Exception e) {
            log.error("pgcrypto availability check failed: {}", e.getMessage());
            throw new ApiException(
                    "PostgreSQL is not reachable. DB-level encryption requires PostgreSQL (not H2).",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
        if (count == null || count == 0) {
            try {
                jdbcTemplate.execute("CREATE EXTENSION IF NOT EXISTS pgcrypto");
            } catch (Exception ex) {
                log.error("Failed to create pgcrypto extension: {}", ex.getMessage());
                throw new ApiException(
                        "pgcrypto extension is not available. Ensure PostgreSQL is used and the extension can be created.",
                        HttpStatus.SERVICE_UNAVAILABLE);
            }
        }
    }

    @Transactional
    public EncryptedValueResponse write(String plaintext, Long userId, String ip) {
        ensurePgcrypto();
        String plainKey = keyService.requirePlainKey(EncryptionType.PGCRYPTO);

        String ciphertext;
        try {
            ciphertext = jdbcTemplate.queryForObject(
                    "SELECT encode(pgp_sym_encrypt(?, ?), 'base64')",
                    String.class, plaintext, plainKey);
        } catch (Exception e) {
            log.error("pgcrypto encrypt failed: {}", e.getMessage());
            throw new ApiException("pgcrypto encryption failed: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }

        EncryptedValuePg entity = EncryptedValuePg.builder()
                .valueCiphertext(ciphertext)
                .collectedAt(Instant.now())
                .build();
        entity = repository.save(entity);

        auditService.log(userId, "ENCRYPTION_VALUE_WRITE", "ENCRYPTION", entity.getId(),
                Map.of("type", "PGCRYPTO"), ip);

        return EncryptedValueResponse.builder()
                .id(entity.getId())
                .ciphertext(entity.getValueCiphertext())
                .plaintext(null)
                .collectedAt(entity.getCollectedAt())
                .build();
    }

    public List<EncryptedValueResponse> list(boolean decrypt, Long userId, String ip) {
        ensurePgcrypto();
        List<EncryptedValuePg> rows = repository.findLatest(50);

        if (decrypt) {
            auditService.log(userId, "ENCRYPTION_DECRYPT_VIEW", "ENCRYPTION", null,
                    Map.of("type", "PGCRYPTO", "count", rows.size()), ip);
        }

        String plainKey = decrypt ? keyService.requirePlainKey(EncryptionType.PGCRYPTO) : null;

        return rows.stream().map(r -> {
            String plain = null;
            if (decrypt && plainKey != null) {
                try {
                    plain = jdbcTemplate.queryForObject(
                            "SELECT pgp_sym_decrypt(decode(?, 'base64'), ?)",
                            String.class, r.getValueCiphertext(), plainKey);
                } catch (Exception e) {
                    plain = "[decrypt error: invalid key?]";
                }
            }
            return EncryptedValueResponse.builder()
                    .id(r.getId())
                    .ciphertext(r.getValueCiphertext())
                    .plaintext(plain)
                    .collectedAt(r.getCollectedAt())
                    .build();
        }).toList();
    }
}
