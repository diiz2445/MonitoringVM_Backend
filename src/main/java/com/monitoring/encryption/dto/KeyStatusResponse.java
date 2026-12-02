package com.monitoring.encryption.dto;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class KeyStatusResponse {
    private boolean configured;
    private String hint;
    private Instant lastChanged;
}
