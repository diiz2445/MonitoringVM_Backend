package com.monitoring.dashboard.dto;

import com.monitoring.common.WidgetType;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class UpdateWidgetRequest {
    private String title;
    private WidgetType widgetType;
    private List<Long> metricIds;
    private Integer positionX;
    private Integer positionY;
    private Integer width;
    private Integer height;
    private Map<String, Object> settings;
}
