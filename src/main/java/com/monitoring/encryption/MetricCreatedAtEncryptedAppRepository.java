package com.monitoring.encryption;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MetricCreatedAtEncryptedAppRepository extends JpaRepository<MetricCreatedAtEncryptedApp, Long> {

    Optional<MetricCreatedAtEncryptedApp> findByMetricId(Long metricId);

    List<MetricCreatedAtEncryptedApp> findTop50ByOrderByCreatedAtDesc();
}