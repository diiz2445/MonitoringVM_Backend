package com.monitoring.encryption;

import com.monitoring.encryption.dto.ColumnEncryptedResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Handles app-level AES-256-GCM encryption of the metrics.created_at column.
 * On each metric creation, the created_at timestamp is encrypted and stored
 * in the metrics_created_at_encrypted_app table.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MetricColumnEncryptionService {

    private final EncryptionKeyService keyService;
    private final MetricCreatedAtEncryptedAppRepository repository;

    /**
     * Called by MetricService after creating a metric.
     * Encrypts the created_at timestamp and stores it.
     */
    @Transactional
    public void encryptAndStore(Long metricId, Instant createdAt, Long userId, String ip) {
        String plainKey = keyService.requirePlainKey(EncryptionType.APP);
        SecretKey key = CryptoUtils.deriveKey(plainKey);
        String plaintext = createdAt.toString();
        CryptoUtils.AesResult result = CryptoUtils.encryptWithIv(plaintext, key);

        MetricCreatedAtEncryptedApp entity = MetricCreatedAtEncryptedApp.builder()
                .metricId(metricId)
                .createdAtCiphertext(result.ciphertextBase64())
                .iv(result.ivBase64())
                .original(createdAt)
                .build();
        repository.save(entity);
    }

    public List<ColumnEncryptedResponse> list(boolean decrypt, Long userId, String ip) {
        List<MetricCreatedAtEncryptedApp> rows = repository.findTop50ByOrderByCreatedAtDesc();
        SecretKey key = null;
        if (decrypt) {
            String plainKey = keyService.requirePlainKey(EncryptionType.APP);
            key = CryptoUtils.deriveKey(plainKey);
        }
        final SecretKey sk = key;

        return rows.stream().map(r -> {
            String plain = null;
            if (decrypt && sk != null) {
                try {
                    plain = CryptoUtils.decryptWithIv(r.getCreatedAtCiphertext(), r.getIv(), sk);
                } catch (Exception e) {
                    plain = "[decrypt error]";
                }
            }
            return ColumnEncryptedResponse.builder()
                    .id(r.getMetricId())
                    .ciphertext(r.getCreatedAtCiphertext())
                    .plaintext(plain)
                    .original(r.getOriginal())
                    .createdAt(r.getCreatedAt())
                    .build();
        }).toList();
    }
}