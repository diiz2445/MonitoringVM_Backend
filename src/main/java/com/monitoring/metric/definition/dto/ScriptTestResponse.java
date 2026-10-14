package com.monitoring.metric.definition.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ScriptTestResponse {
    private boolean success;
    private String rawOutput;
    private Double extractedValue;
    private long executionMs;
    private String error;
}
