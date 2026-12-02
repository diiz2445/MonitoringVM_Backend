package com.monitoring.backup;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "monitoring.backup")
public class BackupProperties {
    /** Root directory for server-side backups (path traversal forbidden outside). */
    private String baseDir = "./data/backups";
    private int maxUploadMb = 100;
}
