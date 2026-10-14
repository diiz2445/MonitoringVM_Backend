package com.monitoring.metric.definition.dto;

import com.monitoring.common.ValueType;
import lombok.Data;

@Data
public class UpdateMetricRequest {
    private String name;
    private String description;
    private String script;
    private String unit;
    private ValueType valueType;
    private String jsonPath;
    private Boolean isActive;
}
