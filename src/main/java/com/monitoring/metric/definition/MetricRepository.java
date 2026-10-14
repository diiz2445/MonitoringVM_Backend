package com.monitoring.metric.definition;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface MetricRepository extends JpaRepository<Metric, Long> {
    Optional<Metric> findByName(String name);
    boolean existsByName(String name);

    List<Metric> findByActiveTrue();

    @Query("SELECT m FROM Metric m WHERE m.system = true OR m.createdBy.id = :userId")
    Page<Metric> findVisibleToUser(Long userId, Pageable pageable);

    Page<Metric> findByCreatedById(Long userId, Pageable pageable);
    Page<Metric> findBySystem(boolean system, Pageable pageable);
    Page<Metric> findByActive(boolean active, Pageable pageable);
}
