package com.monitoring.dashboard.dto;

import com.monitoring.dashboard.Dashboard;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
@Builder
public class DashboardDetailResponse {
    private Long id;
    private String name;
    private String description;
    private boolean isSystem;
    private Long ownerId;
    private Instant createdAt;
    private Instant updatedAt;
    private List<WidgetResponse> widgets;

    public static DashboardDetailResponse from(Dashboard d) {
        return DashboardDetailResponse.builder()
                .id(d.getId())
                .name(d.getName())
                .description(d.getDescription())
                .isSystem(d.isSystem())
                .ownerId(d.getOwner() != null ? d.getOwner().getId() : null)
                .createdAt(d.getCreatedAt())
                .updatedAt(d.getUpdatedAt())
                .widgets(d.getWidgets().stream().map(WidgetResponse::from).toList())
                .build();
    }
}
