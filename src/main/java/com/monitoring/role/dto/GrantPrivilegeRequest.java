package com.monitoring.role.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

@Data
public class GrantPrivilegeRequest {
    @NotBlank
    private String tableName;
    private List<String> privileges = List.of("SELECT");
    private boolean revoke;
}