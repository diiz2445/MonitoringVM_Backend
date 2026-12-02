package com.monitoring.encryption.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SetKeyRequest {
    @NotBlank
    @Size(min = 8, max = 256)
    private String key;
}
