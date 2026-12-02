package com.monitoring.encryption;

import com.monitoring.audit.AuditService;
import com.monitoring.encryption.dto.EncryptedValueResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AppEncryptionService {

    private final EncryptionKeyService keyService;
    private final EncryptedValueAppRepository repository;
    private final AuditService auditService;

    @Transactional
    public EncryptedValueResponse write(String plaintext, Long userId, String ip) {
        String plainKey = keyService.requirePlainKey(EncryptionType.APP);
        SecretKey key = CryptoUtils.deriveKey(plainKey);
        CryptoUtils.AesResult result = CryptoUtils.encryptWithIv(plaintext, key);

        EncryptedValueApp entity = EncryptedValueApp.builder()
                .valueCiphertext(result.ciphertextBase64())
                .iv(result.ivBase64())
                .collectedAt(Instant.now())
                .build();
        entity = repository.save(entity);

        auditService.log(userId, "ENCRYPTION_VALUE_WRITE", "ENCRYPTION", entity.getId(),
                java.util.Map.of("type", "APP"), ip);

        return EncryptedValueResponse.builder()
                .id(entity.getId())
                .ciphertext(entity.getValueCiphertext())
                .plaintext(null)
                .collectedAt(entity.getCollectedAt())
                .build();
    }

    public List<EncryptedValueResponse> list(boolean decrypt, Long userId, String ip) {
        List<EncryptedValueApp> rows = repository.findLatest(50);
        SecretKey key = null;
        if (decrypt) {
            String plainKey = keyService.requirePlainKey(EncryptionType.APP);
            key = CryptoUtils.deriveKey(plainKey);
            auditService.log(userId, "ENCRYPTION_DECRYPT_VIEW", "ENCRYPTION", null,
                    java.util.Map.of("type", "APP", "count", rows.size()), ip);
        }
        final SecretKey sk = key;
        return rows.stream().map(r -> {
            String plain = null;
            if (decrypt && sk != null) {
                try {
                    plain = CryptoUtils.decryptWithIv(r.getValueCiphertext(), r.getIv(), sk);
                } catch (Exception e) {
                    plain = "[decrypt error]";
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
