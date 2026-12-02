package com.monitoring.role.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateRoleRequest {
    @NotBlank @Size(max = 50)
    private String name;
    @Size(max = 500)
    private String description;
}