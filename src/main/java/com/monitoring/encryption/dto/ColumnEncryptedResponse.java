package com.monitoring.encryption.dto;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class ColumnEncryptedResponse {
    private Long id;
    private String ciphertext;
    private String plaintext;
    private Instant createdAt;
    private Instant original; // for metrics created_at
}