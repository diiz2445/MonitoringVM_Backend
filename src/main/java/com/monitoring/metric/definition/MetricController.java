package com.monitoring.metric.definition;

import com.monitoring.metric.definition.dto.*;
import com.monitoring.metric.storage.dto.MetricValueResponse;
import com.monitoring.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/metrics")
@RequiredArgsConstructor
public class MetricController {

    private final MetricService metricService;

    @GetMapping
    public Page<MetricResponse> list(
            @RequestParam(required = false) Boolean isSystem,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(required = false) Boolean own,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal) {
        return metricService.list(isSystem, isActive, own, principal, PageRequest.of(page, size));
    }

    @GetMapping("/{id}")
    public MetricResponse get(@PathVariable Long id,
                              @AuthenticationPrincipal UserPrincipal principal) {
        return metricService.get(id, principal);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MetricResponse create(@Valid @RequestBody CreateMetricRequest req,
                                 @AuthenticationPrincipal UserPrincipal principal,
                                 HttpServletRequest http) {
        return metricService.create(req, principal, clientIp(http));
    }

    @PutMapping("/{id}")
    public MetricResponse update(@PathVariable Long id,
                                 @RequestBody UpdateMetricRequest req,
                                 @AuthenticationPrincipal UserPrincipal principal,
                                 HttpServletRequest http) {
        return metricService.update(id, req, principal, clientIp(http));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id,
                       @AuthenticationPrincipal UserPrincipal principal,
                       HttpServletRequest http) {
        metricService.delete(id, principal, clientIp(http));
    }

    @PostMapping("/{id}/test")
    public ScriptTestResponse test(@PathVariable Long id,
                                   @AuthenticationPrincipal UserPrincipal principal) {
        return metricService.test(id, principal);
    }

    @GetMapping("/{id}/values")
    public List<MetricValueResponse> values(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "500") int limit,
            @AuthenticationPrincipal UserPrincipal principal) {
        return metricService.getValues(id, from, to, Math.min(limit, 10000), principal);
    }

    private String clientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        return (xff != null && !xff.isBlank()) ? xff.split(",")[0].trim() : request.getRemoteAddr();
    }
}
