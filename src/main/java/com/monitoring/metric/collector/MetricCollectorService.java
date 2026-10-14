package com.monitoring.metric.collector;

import com.monitoring.audit.AuditService;
import com.monitoring.metric.definition.Metric;
import com.monitoring.metric.definition.MetricRepository;
import com.monitoring.metric.storage.MetricValue;
import com.monitoring.metric.storage.MetricValueRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Semaphore;

@Slf4j
@Service
@RequiredArgsConstructor
public class MetricCollectorService {

    private final MetricRepository metricRepository;
    private final MetricValueRepository metricValueRepository;
    private final ScriptExecutor scriptExecutor;
    private final JsonPathExtractor jsonPathExtractor;
    private final AuditService auditService;

    @Value("${monitoring.collector.max-concurrent-scripts:4}")
    private int maxConcurrent;

    private Semaphore semaphore;

    @jakarta.annotation.PostConstruct
    void init() {
        semaphore = new Semaphore(maxConcurrent);
    }

    @Scheduled(fixedDelayString = "${monitoring.collector.interval-ms:30000}")
    public void collectAll() {
        List<Metric> active = metricRepository.findByActiveTrue();
        log.debug("Collecting {} active metrics", active.size());
        for (Metric metric : active) {
            try {
                if (semaphore.tryAcquire()) {
                    try {
                        collectOne(metric);
                    } finally {
                        semaphore.release();
                    }
                } else {
                    log.warn("Skipping metric {} — concurrent limit reached", metric.getName());
                }
            } catch (Exception e) {
                log.error("Unexpected error collecting metric {}: {}", metric.getName(), e.getMessage());
            }
        }
    }

    @Transactional
    public void collectOne(Metric metric) {
        ScriptExecutor.ExecutionResult result = scriptExecutor.execute(metric.getScript());
        if (!result.success()) {
            log.warn("Script error for metric {}: {}", metric.getName(), result.error());
            auditService.log(null, "SCRIPT_ERROR", "METRIC", metric.getId(),
                    Map.of("error", result.error() != null ? result.error() : "unknown"), null);
            return;
        }
        try {
            Double value = jsonPathExtractor.extract(result.output(), metric.getJsonPath());
            MetricValue mv = MetricValue.builder()
                    .metric(metric)
                    .value(value)
                    .collectedAt(Instant.now())
                    .build();
            metricValueRepository.save(mv);
            log.debug("Saved value {} for metric {}", value, metric.getName());
        } catch (Exception e) {
            log.warn("Parse error for metric {}: {}", metric.getName(), e.getMessage());
            auditService.log(null, "SCRIPT_ERROR", "METRIC", metric.getId(),
                    Map.of("error", e.getMessage()), null);
        }
    }
}
