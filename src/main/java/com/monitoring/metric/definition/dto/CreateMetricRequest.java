package com.monitoring.metric.definition.dto;

import com.monitoring.common.ValueType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateMetricRequest {
    @NotBlank @Size(max = 100)
    private String name;
    private String description;
    @NotBlank
    private String script;
    @Size(max = 30)
    private String unit;
    @NotNull
    private ValueType valueType;
    @NotBlank
    private String jsonPath;
    private Boolean isActive = true;
}
