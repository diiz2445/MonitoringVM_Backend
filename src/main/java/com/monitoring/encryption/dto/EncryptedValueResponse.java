package com.monitoring.encryption.dto;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class EncryptedValueResponse {
    private Long id;
    private String ciphertext;
    private String plaintext; // null if decrypt=false or error
    private Instant collectedAt;
}
