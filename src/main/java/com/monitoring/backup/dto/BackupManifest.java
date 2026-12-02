package com.monitoring.backup.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BackupManifest {
    public static final String FORMAT = "monitoring-backup-json-v1";

    private String format;
    private Instant createdAt;
    private String appVersion;

    private List<Map<String, Object>> users;
    private List<Map<String, Object>> metrics;
    private List<Map<String, Object>> dashboards;
    private List<Map<String, Object>> dashboardWidgets;
    private List<Map<String, Object>> metricValues;
    private List<Map<String, Object>> encryptionKeys;
    private List<Map<String, Object>> encryptedValuesApp;
    private List<Map<String, Object>> encryptedValuesPg;
    private List<Map<String, Object>> auditLog;
}
