package com.monitoring.backup.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class BackupStatusResponse {
    private String baseDir;
    private int maxUploadMb;
    private List<ServerFileInfo> serverFiles;

    @Data
    @Builder
    public static class ServerFileInfo {
        private String name;
        private long sizeBytes;
        private String lastModified;
    }
}
