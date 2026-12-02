package com.monitoring.backup;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.monitoring.audit.AuditService;
import com.monitoring.backup.dto.BackupManifest;
import com.monitoring.backup.dto.RestoreResponse;
import com.monitoring.common.ApiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Slf4j
@Service
@RequiredArgsConstructor
public class BackupImportService {

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final AuditService auditService;
    private final BackupProperties properties;
    private final BackupPathValidator pathValidator;

    private long maxBytes() {
        return properties.getMaxUploadMb() * 1024L * 1024L;
    }

    @Transactional
    public RestoreResponse restore(MultipartFile file, Long userId, String ip) {
        if (file == null || file.isEmpty()) {
            throw new ApiException("Backup file is required", HttpStatus.BAD_REQUEST);
        }
        if (file.getSize() > maxBytes()) {
            throw new ApiException("File exceeds max size " + properties.getMaxUploadMb() + " MB",
                    HttpStatus.BAD_REQUEST);
        }
        String filename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "upload.zip";
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new ApiException("Cannot read uploaded file: " + e.getMessage(), HttpStatus.BAD_REQUEST);
        }
        return restoreBytes(bytes, filename, userId, ip);
    }

    /** Restore from a ZIP that already lives under the configured backup base directory. */
    @Transactional
    public RestoreResponse restoreFromServer(String serverPath, Long userId, String ip) {
        Path path = pathValidator.resolveExistingFile(serverPath);
        byte[] bytes;
        try {
            if (Files.size(path) > maxBytes()) {
                throw new ApiException("File exceeds max size " + properties.getMaxUploadMb() + " MB",
                        HttpStatus.BAD_REQUEST);
            }
            bytes = Files.readAllBytes(path);
        } catch (IOException e) {
            throw new ApiException("Cannot read backup file: " + e.getMessage(), HttpStatus.BAD_REQUEST);
        }
        return restoreBytes(bytes, path.getFileName().toString(), userId, ip);
    }

    private RestoreResponse restoreBytes(byte[] bytes, String filename, Long userId, String ip) {
        try {
            BackupManifest manifest = parseZip(bytes);
            if (!BackupManifest.FORMAT.equals(manifest.getFormat())) {
                throw new ApiException("Unsupported backup format: " + manifest.getFormat(),
                        HttpStatus.BAD_REQUEST);
            }
            apply(manifest);
            auditService.log(userId, "BACKUP_RESTORE", "BACKUP", null,
                    Map.of("filename", filename, "sizeBytes", bytes.length, "success", true), ip);
            return RestoreResponse.builder()
                    .success(true)
                    .message("Restore completed. Please re-login.")
                    .filename(filename)
                    .build();
        } catch (ApiException e) {
            auditService.log(userId, "BACKUP_RESTORE", "BACKUP", null,
                    Map.of("filename", filename, "sizeBytes", bytes.length, "success", false,
                            "errorMessage", e.getMessage()), ip);
            throw e;
        } catch (Exception e) {
            log.error("Restore failed", e);
            auditService.log(userId, "BACKUP_RESTORE", "BACKUP", null,
                    Map.of("filename", filename, "success", false, "errorMessage", e.getMessage()), ip);
            throw new ApiException("Restore failed: " + e.getMessage(), HttpStatus.BAD_REQUEST);
        }
    }

    private BackupManifest parseZip(byte[] bytes) throws IOException {
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if ("backup.json".equals(entry.getName()) || entry.getName().endsWith("/backup.json")) {
                    return objectMapper.readValue(zis.readAllBytes(), BackupManifest.class);
                }
            }
        }
        // Maybe plain JSON
        try {
            return objectMapper.readValue(bytes, BackupManifest.class);
        } catch (Exception ignored) {
            // fall through
        }
        throw new ApiException("Invalid backup file: backup.json not found in ZIP", HttpStatus.BAD_REQUEST);
    }

    private void apply(BackupManifest m) {
        // Children first
        execSafe("DELETE FROM metric_values");
        execSafe("DELETE FROM metric_values_encrypted_app");
        execSafe("DELETE FROM metric_values_encrypted_pg");
        execSafe("DELETE FROM dashboard_widgets");
        execSafe("DELETE FROM refresh_tokens");
        execSafe("DELETE FROM audit_log");
        execSafe("DELETE FROM dashboards");
        execSafe("DELETE FROM metrics");
        execSafe("DELETE FROM encryption_keys");
        execSafe("DELETE FROM users");

        insertUsers(m.getUsers());
        insertMetrics(m.getMetrics());
        insertDashboards(m.getDashboards());
        insertWidgets(m.getDashboardWidgets());
        insertMetricValues(m.getMetricValues());
        insertEncryptionKeys(m.getEncryptionKeys());
        insertEncApp(m.getEncryptedValuesApp());
        insertEncPg(m.getEncryptedValuesPg());
        insertAudit(m.getAuditLog());

        resetSequence("users");
        resetSequence("metrics");
        resetSequence("dashboards");
        resetSequence("dashboard_widgets");
        resetSequence("metric_values");
        resetSequence("encryption_keys");
        resetSequence("metric_values_encrypted_app");
        resetSequence("metric_values_encrypted_pg");
        resetSequence("audit_log");
    }

    private void execSafe(String sql) {
        try {
            jdbc.execute(sql);
        } catch (Exception e) {
            log.debug("Skip SQL (table may be missing): {} — {}", sql, e.getMessage());
        }
    }

    private void resetSequence(String table) {
        try {
            jdbc.execute("SELECT setval(pg_get_serial_sequence('" + table + "', 'id'), " +
                    "COALESCE((SELECT MAX(id) FROM " + table + "), 1))");
        } catch (Exception e) {
            // H2 or missing sequence — ignore
            log.debug("Sequence reset skipped for {}: {}", table, e.getMessage());
        }
    }

    private Object ts(Object v) {
        if (v == null) return null;
        try {
            if (v instanceof Instant inst) return Timestamp.from(inst);
            if (v instanceof Timestamp t) return t;
            if (v instanceof java.util.Date d) return new Timestamp(d.getTime());
            String s = v.toString().trim();
            if (s.isEmpty()) return null;
            // ISO-8601
            if (s.contains("T")) {
                if (!s.endsWith("Z") && !s.contains("+") && s.indexOf('-', 10) < 0) {
                    s = s + "Z";
                }
                // strip nanos beyond millis if needed
                return Timestamp.from(Instant.parse(s));
            }
            // "2026-11-26 10:00:00" or with offset
            if (s.length() >= 19 && s.charAt(10) == ' ') {
                s = s.substring(0, 10) + "T" + s.substring(11);
                if (s.length() == 19) s = s + "Z";
                return Timestamp.from(Instant.parse(s));
            }
            return Timestamp.valueOf(v.toString());
        } catch (Exception e) {
            return null;
        }
    }

    private void insertUsers(List<Map<String, Object>> rows) {
        if (rows == null) return;
        for (Map<String, Object> r : rows) {
            jdbc.update("""
                    INSERT INTO users (id, login, password_hash, role, status, created_at, updated_at, last_login_at)
                    VALUES (?,?,?,?,?,?,?,?)
                    """,
                    r.get("id"), r.get("login"), r.get("password_hash"), r.get("role"), r.get("status"),
                    ts(r.get("created_at")), ts(r.get("updated_at")), ts(r.get("last_login_at")));
        }
    }

    private void insertMetrics(List<Map<String, Object>> rows) {
        if (rows == null) return;
        for (Map<String, Object> r : rows) {
            jdbc.update("""
                    INSERT INTO metrics (id, name, description, script, unit, value_type, json_path,
                        is_system, is_active, created_by, created_at, updated_at)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?)
                    """,
                    r.get("id"), r.get("name"), r.get("description"), r.get("script"), r.get("unit"),
                    r.get("value_type"), r.get("json_path"),
                    bool(r.get("is_system")), bool(r.get("is_active")), r.get("created_by"),
                    ts(r.get("created_at")), ts(r.get("updated_at")));
        }
    }

    private void insertDashboards(List<Map<String, Object>> rows) {
        if (rows == null) return;
        for (Map<String, Object> r : rows) {
            jdbc.update("""
                    INSERT INTO dashboards (id, name, description, is_system, owner_id, created_at, updated_at)
                    VALUES (?,?,?,?,?,?,?)
                    """,
                    r.get("id"), r.get("name"), r.get("description"), bool(r.get("is_system")),
                    r.get("owner_id"), ts(r.get("created_at")), ts(r.get("updated_at")));
        }
    }

    private void insertWidgets(List<Map<String, Object>> rows) {
        if (rows == null) return;
        for (Map<String, Object> r : rows) {
            Object metricIds = r.get("metric_ids");
            String metricIdsSql = metricIds == null ? null : metricIds.toString();
            // PostgreSQL array: {1,2,3} or [1,2,3]
            if (metricIdsSql != null && metricIdsSql.startsWith("[")) {
                metricIdsSql = metricIdsSql.replace('[', '{').replace(']', '}');
            }
            Object settings = r.get("settings");
            String settingsJson = settings == null ? "{}" : settings.toString();
            jdbc.update("""
                    INSERT INTO dashboard_widgets (id, dashboard_id, title, widget_type, metric_ids,
                        position_x, position_y, width, height, settings, created_at)
                    VALUES (?,?,?,?,?::bigint[],?,?,?,?,?::jsonb,?)
                    """,
                    r.get("id"), r.get("dashboard_id"), r.get("title"), r.get("widget_type"),
                    metricIdsSql,
                    r.get("position_x"), r.get("position_y"), r.get("width"), r.get("height"),
                    settingsJson, ts(r.get("created_at")));
        }
    }

    private void insertMetricValues(List<Map<String, Object>> rows) {
        if (rows == null) return;
        for (Map<String, Object> r : rows) {
            Object labels = r.get("labels");
            String labelsJson = labels == null ? "{}" : labels.toString();
            jdbc.update("""
                    INSERT INTO metric_values (id, metric_id, value, collected_at, labels)
                    VALUES (?,?,?,?,?::jsonb)
                    """,
                    r.get("id"), r.get("metric_id"), r.get("value"),
                    ts(r.get("collected_at")), labelsJson);
        }
    }

    private void insertEncryptionKeys(List<Map<String, Object>> rows) {
        if (rows == null) return;
        for (Map<String, Object> r : rows) {
            try {
                jdbc.update("""
                        INSERT INTO encryption_keys (id, type, key_encrypted, key_hint, created_at, updated_at, updated_by)
                        VALUES (?,?,?,?,?,?,?)
                        """,
                        r.get("id"), r.get("type"), r.get("key_encrypted"), r.get("key_hint"),
                        ts(r.get("created_at")), ts(r.get("updated_at")), r.get("updated_by"));
            } catch (Exception e) {
                log.debug("Skip encryption_keys row: {}", e.getMessage());
            }
        }
    }

    private void insertEncApp(List<Map<String, Object>> rows) {
        if (rows == null) return;
        for (Map<String, Object> r : rows) {
            try {
                Object labels = r.get("labels");
                String labelsJson = labels == null ? "{}" : labels.toString();
                jdbc.update("""
                        INSERT INTO metric_values_encrypted_app (id, value_ciphertext, iv, collected_at, labels)
                        VALUES (?,?,?,?,?::jsonb)
                        """,
                        r.get("id"), r.get("value_ciphertext"), r.get("iv"),
                        ts(r.get("collected_at")), labelsJson);
            } catch (Exception e) {
                log.debug("Skip enc_app row: {}", e.getMessage());
            }
        }
    }

    private void insertEncPg(List<Map<String, Object>> rows) {
        if (rows == null) return;
        for (Map<String, Object> r : rows) {
            try {
                Object labels = r.get("labels");
                String labelsJson = labels == null ? "{}" : labels.toString();
                jdbc.update("""
                        INSERT INTO metric_values_encrypted_pg (id, value_ciphertext, collected_at, labels)
                        VALUES (?,?,?,?::jsonb)
                        """,
                        r.get("id"), r.get("value_ciphertext"),
                        ts(r.get("collected_at")), labelsJson);
            } catch (Exception e) {
                log.debug("Skip enc_pg row: {}", e.getMessage());
            }
        }
    }

    private void insertAudit(List<Map<String, Object>> rows) {
        if (rows == null) return;
        for (Map<String, Object> r : rows) {
            Object details = r.get("details");
            String detailsJson = details == null ? "{}" : details.toString();
            jdbc.update("""
                    INSERT INTO audit_log (id, user_id, action, entity_type, entity_id, details, ip_address, created_at)
                    VALUES (?,?,?,?,?,?::jsonb,?::varchar,?)
                    """,
                    r.get("id"), r.get("user_id"), r.get("action"), r.get("entity_type"), r.get("entity_id"),
                    detailsJson, r.get("ip_address"), ts(r.get("created_at")));
        }
    }

    private boolean bool(Object v) {
        if (v == null) return false;
        if (v instanceof Boolean b) return b;
        return Boolean.parseBoolean(v.toString());
    }
}
