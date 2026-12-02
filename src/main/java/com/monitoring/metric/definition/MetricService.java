package com.monitoring.metric.definition;

import com.monitoring.audit.AuditService;
import com.monitoring.common.ApiException;
import com.monitoring.common.Role;
import com.monitoring.encryption.MetricColumnEncryptionService;
import com.monitoring.metric.collector.JsonPathExtractor;
import com.monitoring.metric.collector.ScriptExecutor;
import com.monitoring.metric.definition.dto.*;
import com.monitoring.metric.storage.MetricValue;
import com.monitoring.metric.storage.MetricValueRepository;
import com.monitoring.metric.storage.dto.MetricValueResponse;
import com.monitoring.role.PermissionChecker;
import com.monitoring.security.UserPrincipal;
import com.monitoring.user.User;
import com.monitoring.user.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class MetricService {

    private final MetricRepository metricRepository;
    private final MetricValueRepository metricValueRepository;
    private final UserRepository userRepository;
    private final ScriptExecutor scriptExecutor;
    private final JsonPathExtractor jsonPathExtractor;
    private final AuditService auditService;
    private final PermissionChecker permissionChecker;
    private final MetricColumnEncryptionService metricColumnEncryptionService;

    public Page<MetricResponse> list(Boolean isSystem, Boolean isActive, Boolean own,
                                     UserPrincipal principal, Pageable pageable) {
        permissionChecker.requireRead(principal, "METRICS");
        if (Boolean.TRUE.equals(own)) {
            return metricRepository.findByCreatedById(principal.getId(), pageable).map(MetricResponse::from);
        }
        if (principal.getRole() == Role.ADMIN) {
            if (isSystem != null) {
                return metricRepository.findBySystem(isSystem, pageable).map(MetricResponse::from);
            }
            if (isActive != null) {
                return metricRepository.findByActive(isActive, pageable).map(MetricResponse::from);
            }
            return metricRepository.findAll(pageable).map(MetricResponse::from);
        }
        return metricRepository.findVisibleToUser(principal.getId(), pageable).map(MetricResponse::from);
    }

    public MetricResponse get(Long id, UserPrincipal principal) {
        permissionChecker.requireRead(principal, "METRICS");
        return MetricResponse.from(find(id));
    }

    @Transactional
    public MetricResponse create(CreateMetricRequest req, UserPrincipal principal, String ip) {
        permissionChecker.requireCreate(principal, "METRICS");
        if (metricRepository.existsByName(req.getName())) {
            throw new ApiException("Metric name already exists", HttpStatus.CONFLICT);
        }
        User creator = userRepository.findById(principal.getId()).orElseThrow();
        Metric metric = Metric.builder()
                .name(req.getName())
                .description(req.getDescription())
                .script(req.getScript())
                .unit(req.getUnit())
                .valueType(req.getValueType())
                .jsonPath(req.getJsonPath())
                .system(false)
                .active(req.getIsActive() != null ? req.getIsActive() : true)
                .createdBy(creator)
                .build();
        metric = metricRepository.save(metric);
        auditService.log(principal.getId(), "METRIC_CREATE", "METRIC", metric.getId(), null, ip);
        // App-level encryption: encrypt the created_at timestamp
        try {
            metricColumnEncryptionService.encryptAndStore(metric.getId(), metric.getCreatedAt(), principal.getId(), ip);
        } catch (Exception e) {
            log.warn("Failed to encrypt created_at for metric {}: {}", metric.getId(), e.getMessage());
        }
        return MetricResponse.from(metric);
    }

    @Transactional
    public MetricResponse update(Long id, UpdateMetricRequest req, UserPrincipal principal, String ip) {
        permissionChecker.requireUpdate(principal, "METRICS");
        Metric metric = find(id);
        checkOwnership(metric, principal);

        if (metric.isSystem()) {
            // system metrics: only isActive can be toggled by ADMIN
            if (req.getIsActive() != null && principal.getRole() == Role.ADMIN) {
                metric.setActive(req.getIsActive());
            }
            if (req.getScript() != null || req.getJsonPath() != null) {
                throw new ApiException("Cannot modify script/jsonPath of system metric", HttpStatus.FORBIDDEN);
            }
        } else {
            if (req.getName() != null) metric.setName(req.getName());
            if (req.getDescription() != null) metric.setDescription(req.getDescription());
            if (req.getScript() != null) metric.setScript(req.getScript());
            if (req.getUnit() != null) metric.setUnit(req.getUnit());
            if (req.getValueType() != null) metric.setValueType(req.getValueType());
            if (req.getJsonPath() != null) metric.setJsonPath(req.getJsonPath());
            if (req.getIsActive() != null) metric.setActive(req.getIsActive());
        }
        metric = metricRepository.save(metric);
        auditService.log(principal.getId(), "METRIC_UPDATE", "METRIC", metric.getId(), null, ip);
        return MetricResponse.from(metric);
    }

    @Transactional
    public void delete(Long id, UserPrincipal principal, String ip) {
        permissionChecker.requireDelete(principal, "METRICS");
        Metric metric = find(id);
        if (metric.isSystem()) {
            throw new ApiException("Cannot delete system metric", HttpStatus.CONFLICT);
        }
        checkOwnership(metric, principal);
        metricRepository.delete(metric);
        auditService.log(principal.getId(), "METRIC_DELETE", "METRIC", id, null, ip);
    }

    public ScriptTestResponse test(Long id, UserPrincipal principal) {
        permissionChecker.requireRead(principal, "METRICS");
        Metric metric = find(id);
        checkOwnership(metric, principal);

        ScriptExecutor.ExecutionResult result = scriptExecutor.execute(metric.getScript());
        if (!result.success()) {
            return ScriptTestResponse.builder()
                    .success(false)
                    .error(result.error())
                    .executionMs(result.executionMs())
                    .build();
        }
        try {
            Double value = jsonPathExtractor.extract(result.output(), metric.getJsonPath());
            return ScriptTestResponse.builder()
                    .success(true)
                    .rawOutput(result.output())
                    .extractedValue(value)
                    .executionMs(result.executionMs())
                    .build();
        } catch (Exception e) {
            return ScriptTestResponse.builder()
                    .success(false)
                    .rawOutput(result.output())
                    .error(e.getMessage())
                    .executionMs(result.executionMs())
                    .build();
        }
    }

    public List<MetricValueResponse> getValues(Long metricId, Instant from, Instant to, int limit, UserPrincipal principal) {
        permissionChecker.requireRead(principal, "METRICS");
        find(metricId); // ensure exists
        // Effective bounds: the repository query requires typed, non-null instants
        // (null parameters in typed JPQL break PostgreSQL type inference).
        Instant effectiveFrom = from != null ? from : Instant.EPOCH;
        Instant effectiveTo = to != null ? to : Instant.parse("9999-12-31T23:59:59Z");
        return metricValueRepository.findValues(metricId, effectiveFrom, effectiveTo,
                        PageRequest.of(0, limit))
                .stream().map(MetricValueResponse::from).toList();
    }

    private Metric find(Long id) {
        return metricRepository.findById(id)
                .orElseThrow(() -> new ApiException("Metric not found", HttpStatus.NOT_FOUND));
    }

    private void checkOwnership(Metric metric, UserPrincipal principal) {
        if (principal.getRole() == Role.ADMIN) return;
        if (metric.isSystem()) return; // users can view/test system metrics
        if (metric.getCreatedBy() == null || !metric.getCreatedBy().getId().equals(principal.getId())) {
            throw new ApiException("Access denied to this metric", HttpStatus.FORBIDDEN);
        }
    }
}
