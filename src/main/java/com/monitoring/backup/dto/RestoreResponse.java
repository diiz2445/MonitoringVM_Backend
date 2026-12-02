package com.monitoring.backup.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class RestoreResponse {
    private boolean success;
    private String message;
    private String filename;
}
