package com.monitoring.dashboard.dto;

import lombok.Data;

@Data
public class UpdateDashboardRequest {
    private String name;
    private String description;
}
