package com.monitoring.metric.storage;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

public interface MetricValueRepository extends JpaRepository<MetricValue, Long> {

    @Query(value = """
            SELECT * FROM metric_values
            WHERE metric_id = :metricId
              AND (:from IS NULL OR collected_at >= :from)
              AND (:to IS NULL OR collected_at <= :to)
            ORDER BY collected_at DESC
            LIMIT :limit
            """, nativeQuery = true)
    List<MetricValue> findValues(Long metricId, Instant from, Instant to, int limit);

    @Modifying
    @Query("DELETE FROM MetricValue mv WHERE mv.collectedAt < :before")
    int deleteOlderThan(Instant before);
}
