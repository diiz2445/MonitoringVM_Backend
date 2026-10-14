package com.monitoring.dashboard.dto;

import com.monitoring.common.WidgetType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class CreateWidgetRequest {
    @NotBlank
    private String title;
    @NotNull
    private WidgetType widgetType;
    @NotEmpty
    private List<Long> metricIds;
    private Integer positionX = 0;
    private Integer positionY = 0;
    private Integer width = 6;
    private Integer height = 4;
    private Map<String, Object> settings;
}
