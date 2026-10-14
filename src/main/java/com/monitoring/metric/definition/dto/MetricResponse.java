package com.monitoring.metric.definition.dto;

import com.monitoring.common.ValueType;
import com.monitoring.metric.definition.Metric;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class MetricResponse {
    private Long id;
    private String name;
    private String description;
    private String script;
    private String unit;
    private ValueType valueType;
    private String jsonPath;
    private boolean isSystem;
    private boolean isActive;
    private Long createdBy;
    private Instant createdAt;
    private Instant updatedAt;

    public static MetricResponse from(Metric m) {
        return MetricResponse.builder()
                .id(m.getId())
                .name(m.getName())
                .description(m.getDescription())
                .script(m.getScript())
                .unit(m.getUnit())
                .valueType(m.getValueType())
                .jsonPath(m.getJsonPath())
                .isSystem(m.isSystem())
                .isActive(m.isActive())
                .createdBy(m.getCreatedBy() != null ? m.getCreatedBy().getId() : null)
                .createdAt(m.getCreatedAt())
                .updatedAt(m.getUpdatedAt())
                .build();
    }
}
