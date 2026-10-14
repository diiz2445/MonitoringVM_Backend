package com.monitoring.dashboard.dto;

import com.monitoring.common.WidgetType;
import com.monitoring.dashboard.DashboardWidget;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@Builder
public class WidgetResponse {
    private Long id;
    private Long dashboardId;
    private String title;
    private WidgetType widgetType;
    private List<Long> metricIds;
    private int positionX;
    private int positionY;
    private int width;
    private int height;
    private Map<String, Object> settings;
    private Instant createdAt;

    public static WidgetResponse from(DashboardWidget w) {
        return WidgetResponse.builder()
                .id(w.getId())
                .dashboardId(w.getDashboard().getId())
                .title(w.getTitle())
                .widgetType(w.getWidgetType())
                .metricIds(w.getMetricIds())
                .positionX(w.getPositionX())
                .positionY(w.getPositionY())
                .width(w.getWidth())
                .height(w.getHeight())
                .settings(w.getSettings())
                .createdAt(w.getCreatedAt())
                .build();
    }
}
