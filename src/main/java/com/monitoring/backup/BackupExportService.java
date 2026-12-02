package com.monitoring.backup;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.monitoring.audit.AuditService;
import com.monitoring.backup.dto.BackupManifest;
import com.monitoring.backup.dto.ServerSaveResponse;
import com.monitoring.common.ApiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Slf4j
@Service
@RequiredArgsConstructor
public class BackupExportService {

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final BackupPathValidator pathValidator;
    private final AuditService auditService;

    private static final DateTimeFormatter FILE_TS =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC);

    public String defaultFileName() {
        return "monitoring-backup-" + FILE_TS.format(Instant.now()) + ".zip";
    }

    public byte[] buildZipBytes() {
        try {
            BackupManifest manifest = collect();
            byte[] json = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(manifest);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            try (ZipOutputStream zos = new ZipOutputStream(baos)) {
                ZipEntry entry = new ZipEntry("backup.json");
                zos.putNextEntry(entry);
                zos.write(json);
                zos.closeEntry();
            }
            return baos.toByteArray();
        } catch (IOException e) {
            throw new ApiException("Failed to build backup: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    public void writeDownload(OutputStream out, Long userId, String ip) throws IOException {
        byte[] zip = buildZipBytes();
        out.write(zip);
        out.flush();
        auditService.log(userId, "BACKUP_CREATE", "BACKUP", null,
                Map.of("mode", "download", "filename", defaultFileName(), "sizeBytes", zip.length), ip);
    }

    public ServerSaveResponse saveToServer(String serverPath, Long userId, String ip) {
        String filename = defaultFileName();
        Path target = pathValidator.resolveServerPath(serverPath, filename);
        byte[] zip = buildZipBytes();
        try {
            Files.write(target, zip);
        } catch (IOException e) {
            throw new ApiException("Cannot write backup file: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
        Instant now = Instant.now();
        auditService.log(userId, "BACKUP_CREATE", "BACKUP", null,
                Map.of("mode", "server", "path", target.toString(), "filename", target.getFileName().toString(),
                        "sizeBytes", zip.length), ip);
        return ServerSaveResponse.builder()
                .path(target.toAbsolutePath().toString())
                .filename(target.getFileName().toString())
                .sizeBytes(zip.length)
                .createdAt(now)
                .build();
    }

    private BackupManifest collect() {
        return BackupManifest.builder()
                .format(BackupManifest.FORMAT)
                .createdAt(Instant.now())
                .appVersion("1.0.0")
                .users(query("""
                        SELECT id, login, password_hash, role, status,
                               created_at, updated_at, last_login_at
                        FROM users ORDER BY id
                        """))
                .metrics(query("""
                        SELECT id, name, description, script, unit, value_type, json_path,
                               is_system, is_active, created_by, created_at, updated_at
                        FROM metrics ORDER BY id
                        """))
                .dashboards(query("""
                        SELECT id, name, description, is_system, owner_id, created_at, updated_at
                        FROM dashboards ORDER BY id
                        """))
                .dashboardWidgets(query("""
                        SELECT id, dashboard_id, title, widget_type, metric_ids::text AS metric_ids,
                               position_x, position_y, width, height, settings::text AS settings, created_at
                        FROM dashboard_widgets ORDER BY id
                        """))
                .metricValues(query("""
                        SELECT id, metric_id, value, collected_at, labels::text AS labels
                        FROM metric_values ORDER BY id
                        """))
                .encryptionKeys(safeQuery("""
                        SELECT id, type, key_encrypted, key_hint, created_at, updated_at, updated_by
                        FROM encryption_keys ORDER BY id
                        """))
                .encryptedValuesApp(safeQuery("""
                        SELECT id, value_ciphertext, iv, collected_at, labels::text AS labels
                        FROM metric_values_encrypted_app ORDER BY id
                        """))
                .encryptedValuesPg(safeQuery("""
                        SELECT id, value_ciphertext, collected_at, labels::text AS labels
                        FROM metric_values_encrypted_pg ORDER BY id
                        """))
                .auditLog(query("""
                        SELECT id, user_id, action, entity_type, entity_id,
                               details::text AS details, ip_address::text AS ip_address, created_at
                        FROM audit_log ORDER BY id
                        """))
                .build();
    }

    private List<Map<String, Object>> query(String sql) {
        return jdbc.queryForList(sql);
    }

    /** Tables that may not exist yet (e.g. migration not applied). */
    private List<Map<String, Object>> safeQuery(String sql) {
        try {
            return jdbc.queryForList(sql);
        } catch (Exception e) {
            log.debug("Optional backup table skipped: {}", e.getMessage());
            return List.of();
        }
    }
}
