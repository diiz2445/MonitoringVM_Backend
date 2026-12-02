package com.monitoring.encryption;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.monitoring.common.ApiException;
import com.monitoring.encryption.dto.ColumnEncryptedResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Handles pgcrypto-based encryption of the audit_log.details column.
 * On each audit log write, the details JSON is encrypted via pgp_sym_encrypt
 * and stored in the audit_log_encrypted_pg table.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditColumnEncryptionService {

    private final EncryptionKeyService keyService;
    private final AuditLogEncryptedPgRepository repository;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    private void ensurePgcrypto() {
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

    /**
     * Called by AuditService after saving an audit log entry.
     * Encrypts the details JSON and stores it in audit_log_encrypted_pg.
     */
    @Transactional
    public void encryptAndStore(Long logId, Map<String, Object> details, Long userId, String ip) {
        if (details == null || details.isEmpty()) {
            return;
        }
        ensurePgcrypto();
        String plainKey = keyService.requirePlainKey(EncryptionType.PGCRYPTO);

        String json;
        try {
            json = objectMapper.writeValueAsString(details);
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize audit details for log {}: {}", logId, e.getMessage());
            return;
        }

        String ciphertext;
        try {
            ciphertext = jdbcTemplate.queryForObject(
                    "SELECT encode(pgp_sym_encrypt(?, ?), 'base64')",
                    String.class, json, plainKey);
        } catch (Exception e) {
            log.error("pgcrypto encrypt failed for audit log {}: {}", logId, e.getMessage());
            return;
        }

        AuditLogEncryptedPg entity = AuditLogEncryptedPg.builder()
                .logId(logId)
                .detailsEncrypted(ciphertext)
                .build();
        repository.save(entity);
    }

    public List<ColumnEncryptedResponse> list(boolean decrypt, Long userId, String ip) {
        ensurePgcrypto();
        List<AuditLogEncryptedPg> rows = repository.findTop50ByOrderByCreatedAtDesc();
        String plainKey = decrypt ? keyService.requirePlainKey(EncryptionType.PGCRYPTO) : null;

        return rows.stream().map(r -> {
            String plain = null;
            if (decrypt && plainKey != null) {
                try {
                    plain = jdbcTemplate.queryForObject(
                            "SELECT pgp_sym_decrypt(decode(?, 'base64'), ?)",
                            String.class, r.getDetailsEncrypted(), plainKey);
                } catch (Exception e) {
                    plain = "[decrypt error: invalid key?]";
                }
            }
            return ColumnEncryptedResponse.builder()
                    .id(r.getLogId())
                    .ciphertext(r.getDetailsEncrypted())
                    .plaintext(plain)
                    .createdAt(r.getCreatedAt())
                    .build();
        }).toList();
    }
}