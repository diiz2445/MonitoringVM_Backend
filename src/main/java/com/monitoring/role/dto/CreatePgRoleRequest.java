package com.monitoring.role.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreatePgRoleRequest {
    @NotBlank @Size(max = 63)
    private String roleName;
    @NotBlank @Size(min = 4, max = 128)
    private String password;
}