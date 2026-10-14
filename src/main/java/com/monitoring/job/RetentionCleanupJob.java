package com.monitoring.job;

import com.monitoring.metric.storage.MetricValueRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class RetentionCleanupJob {

    private final MetricValueRepository metricValueRepository;

    @Value("${monitoring.retention.days:30}")
    private int retentionDays;

    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void cleanup() {
        Instant threshold = Instant.now().minus(retentionDays, ChronoUnit.DAYS);
        int deleted = metricValueRepository.deleteOlderThan(threshold);
        log.info("Retention cleanup: deleted {} metric values older than {} days", deleted, retentionDays);
    }
}
