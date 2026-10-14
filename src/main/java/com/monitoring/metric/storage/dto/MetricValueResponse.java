package com.monitoring.metric.storage.dto;

import com.monitoring.metric.storage.MetricValue;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
public class MetricValueResponse {
    private Long id;
    private Long metricId;
    private Double value;
    private Instant collectedAt;
    private Map<String, Object> labels;

    public static MetricValueResponse from(MetricValue v) {
        return MetricValueResponse.builder()
                .id(v.getId())
                .metricId(v.getMetric().getId())
                .value(v.getValue())
                .collectedAt(v.getCollectedAt())
                .labels(v.getLabels())
                .build();
    }
}
