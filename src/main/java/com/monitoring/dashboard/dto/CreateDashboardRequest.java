package com.monitoring.dashboard.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateDashboardRequest {
    @NotBlank @Size(max = 150)
    private String name;
    private String description;
}
