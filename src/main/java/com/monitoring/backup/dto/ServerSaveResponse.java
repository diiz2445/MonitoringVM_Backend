package com.monitoring.backup.dto;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class ServerSaveResponse {
    private String path;
    private long sizeBytes;
    private Instant createdAt;
    private String filename;
}
