package com.monitoring.encryption.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class WriteValueRequest {
    @NotBlank
    @Size(max = 2000)
    private String value;
}
