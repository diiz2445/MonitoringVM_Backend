package com.monitoring.encryption;

import com.monitoring.audit.AuditService;
import com.monitoring.encryption.dto.*;
import com.monitoring.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/encryption")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class EncryptionController {

    private final EncryptionKeyService keyService;
    private final AppEncryptionService appEncryptionService;
    private final PgcryptoEncryptionService pgcryptoEncryptionService;
    private final AuditColumnEncryptionService auditColumnEncryptionService;
    private final MetricColumnEncryptionService metricColumnEncryptionService;
    private final AuditService auditService;

    @GetMapping("/status")
    public EncryptionStatusResponse status() {
        return EncryptionStatusResponse.builder()
                .app(keyService.status(EncryptionType.APP))
                .pgcrypto(keyService.status(EncryptionType.PGCRYPTO))
                .build();
    }

    @PostMapping("/keys/{type}")
    public KeyStatusResponse setKey(@PathVariable String type,
                                    @Valid @RequestBody SetKeyRequest req,
                                    @AuthenticationPrincipal UserPrincipal principal,
                                    HttpServletRequest http) {
        EncryptionType t = EncryptionType.fromPath(type);
        KeyStatusResponse result = keyService.setKey(t, req.getKey(), principal.getId(), clientIp(http));
        auditService.log(principal.getId(), "ENCRYPTION_KEY_SET", "ENCRYPTION", null,
                Map.of("type", t.name()), clientIp(http));
        return result;
    }

    @DeleteMapping("/keys/{type}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetKey(@PathVariable String type,
                         @AuthenticationPrincipal UserPrincipal principal,
                         HttpServletRequest http) {
        EncryptionType t = EncryptionType.fromPath(type);
        keyService.resetKey(t, principal.getId(), clientIp(http));
        auditService.log(principal.getId(), "ENCRYPTION_KEY_RESET", "ENCRYPTION", null,
                Map.of("type", t.name()), clientIp(http));
    }

    @GetMapping("/values/{type}")
    public List<EncryptedValueResponse> listValues(
            @PathVariable String type,
            @RequestParam(defaultValue = "false") boolean decrypt,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest http) {
        EncryptionType t = EncryptionType.fromPath(type);
        return switch (t) {
            case APP -> appEncryptionService.list(decrypt, principal.getId(), clientIp(http));
            case PGCRYPTO -> pgcryptoEncryptionService.list(decrypt, principal.getId(), clientIp(http));
        };
    }

    @PostMapping("/values/{type}")
    @ResponseStatus(HttpStatus.CREATED)
    public EncryptedValueResponse writeValue(
            @PathVariable String type,
            @Valid @RequestBody WriteValueRequest req,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest http) {
        EncryptionType t = EncryptionType.fromPath(type);
        return switch (t) {
            case APP -> appEncryptionService.write(req.getValue(), principal.getId(), clientIp(http));
            case PGCRYPTO -> pgcryptoEncryptionService.write(req.getValue(), principal.getId(), clientIp(http));
        };
    }

    // ── Column-level encryption endpoints ──

    /**
     * List pgcrypto-encrypted audit_log.details.
     */
    @GetMapping("/columns/audit-details")
    public List<ColumnEncryptedResponse> listAuditDetails(
            @RequestParam(defaultValue = "false") boolean decrypt,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest http) {
        List<ColumnEncryptedResponse> result = auditColumnEncryptionService.list(decrypt, principal.getId(), clientIp(http));
        if (decrypt) {
            auditService.log(principal.getId(), "COLUMN_DECRYPT_VIEW", "AUDIT_LOG", null,
                    Map.of("column", "details", "type", "PGCRYPTO", "count", result.size()), clientIp(http));
        }
        return result;
    }

    /**
     * List app-level encrypted metrics.created_at.
     */
    @GetMapping("/columns/metrics-created-at")
    public List<ColumnEncryptedResponse> listMetricsCreatedAt(
            @RequestParam(defaultValue = "false") boolean decrypt,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest http) {
        List<ColumnEncryptedResponse> result = metricColumnEncryptionService.list(decrypt, principal.getId(), clientIp(http));
        if (decrypt) {
            auditService.log(principal.getId(), "COLUMN_DECRYPT_VIEW", "METRICS", null,
                    Map.of("column", "created_at", "type", "APP", "count", result.size()), clientIp(http));
        }
        return result;
    }

    private String clientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        return (xff != null && !xff.isBlank()) ? xff.split(",")[0].trim() : request.getRemoteAddr();
    }
}
