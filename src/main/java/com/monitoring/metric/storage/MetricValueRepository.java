package com.monitoring.metric.storage;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

public interface MetricValueRepository extends JpaRepository<MetricValue, Long> {

    // Typed JPQL with mandatory bounds. Callers pass effective (non-null) from/to values,
    // because "(:param IS NULL OR ...)" makes PostgreSQL fail with
    // "could not determine data type of parameter" for the null parameter.
    @Query("""
            SELECT mv FROM MetricValue mv
            WHERE mv.metric.id = :metricId
              AND mv.collectedAt >= :from
              AND mv.collectedAt <= :to
            ORDER BY mv.collectedAt DESC
            """)
    List<MetricValue> findValues(Long metricId, Instant from, Instant to, Pageable pageable);

    @Modifying
    @Query("DELETE FROM MetricValue mv WHERE mv.collectedAt < :before")
    int deleteOlderThan(Instant before);
}
