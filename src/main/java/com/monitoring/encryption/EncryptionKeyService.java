package com.monitoring.encryption;

import com.monitoring.common.ApiException;
import com.monitoring.encryption.dto.KeyStatusResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import java.time.Instant;

/**
 * Key management for both APP and PGCRYPTO encryption types.
 * Does NOT depend on AuditService to avoid circular dependency
 * (AuditService -> AuditColumnEncryptionService -> EncryptionKeyService -> AuditService).
 * Callers are responsible for audit logging.
 */
@Service
public class EncryptionKeyService {

    private final EncryptionKeyRepository keyRepository;
    private final SecretKey masterKey;

    public EncryptionKeyService(EncryptionKeyRepository keyRepository,
                                @Value("${monitoring.encryption.master-key:DefaultMasterKeyChangeMeInProductionMustBeLong!!}") String masterKeyPassphrase) {
        this.keyRepository = keyRepository;
        this.masterKey = CryptoUtils.deriveKey(masterKeyPassphrase);
    }

    public KeyStatusResponse status(EncryptionType type) {
        return keyRepository.findByType(type)
                .map(k -> KeyStatusResponse.builder()
                        .configured(true)
                        .hint(k.getKeyHint())
                        .lastChanged(k.getUpdatedAt())
                        .build())
                .orElse(KeyStatusResponse.builder().configured(false).build());
    }

    /** Returns plaintext data key or throws if not configured. */
    public String requirePlainKey(EncryptionType type) {
        EncryptionKeyEntity entity = keyRepository.findByType(type)
                .orElseThrow(() -> new ApiException("Encryption key is not set for " + type, HttpStatus.BAD_REQUEST));
        try {
            return CryptoUtils.decryptPacked(entity.getKeyEncrypted(), masterKey);
        } catch (ApiException e) {
            throw new ApiException("Cannot unwrap encryption key (master key mismatch?)", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    public boolean isConfigured(EncryptionType type) {
        return keyRepository.existsByType(type);
    }

    @Transactional
    public KeyStatusResponse setKey(EncryptionType type, String plainKey, Long userId, String ip) {
        String wrapped = CryptoUtils.encrypt(plainKey, masterKey);
        EncryptionKeyEntity entity = keyRepository.findByType(type).orElse(
                EncryptionKeyEntity.builder().type(type).build());
        entity.setKeyEncrypted(wrapped);
        entity.setKeyHint(CryptoUtils.hint(plainKey));
        entity.setUpdatedBy(userId);
        entity.setUpdatedAt(Instant.now());
        keyRepository.save(entity);
        return KeyStatusResponse.builder()
                .configured(true)
                .hint(entity.getKeyHint())
                .lastChanged(entity.getUpdatedAt())
                .build();
    }

    @Transactional
    public void resetKey(EncryptionType type, Long userId, String ip) {
        EncryptionKeyEntity entity = keyRepository.findByType(type)
                .orElseThrow(() -> new ApiException("Key is not set", HttpStatus.NOT_FOUND));
        keyRepository.delete(entity);
    }
}