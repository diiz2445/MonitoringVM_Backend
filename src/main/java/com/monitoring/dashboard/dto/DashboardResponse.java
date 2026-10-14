package com.monitoring.dashboard.dto;

import com.monitoring.dashboard.Dashboard;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class DashboardResponse {
    private Long id;
    private String name;
    private String description;
    private boolean isSystem;
    private Long ownerId;
    private Instant createdAt;
    private Instant updatedAt;

    public static DashboardResponse from(Dashboard d) {
        return DashboardResponse.builder()
                .id(d.getId())
                .name(d.getName())
                .description(d.getDescription())
                .isSystem(d.isSystem())
                .ownerId(d.getOwner() != null ? d.getOwner().getId() : null)
                .createdAt(d.getCreatedAt())
                .updatedAt(d.getUpdatedAt())
                .build();
    }
}
