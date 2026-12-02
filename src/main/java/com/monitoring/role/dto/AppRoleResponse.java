package com.monitoring.role.dto;

import com.monitoring.role.AppRole;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
@Builder
public class AppRoleResponse {
    private Long id;
    private String name;
    private String description;
    private boolean system;
    private Instant createdAt;
    private Long createdById;
    private String createdByLogin;
    private List<RolePermissionResponse> permissions;

    public static AppRoleResponse from(AppRole role) {
        AppRoleResponseBuilder builder = AppRoleResponse.builder()
                .id(role.getId())
                .name(role.getName())
                .description(role.getDescription())
                .system(role.isSystem())
                .createdAt(role.getCreatedAt());
        if (role.getCreatedBy() != null) {
            builder.createdById(role.getCreatedBy().getId())
                    .createdByLogin(role.getCreatedBy().getLogin());
        }
        if (role.getPermissions() != null) {
            builder.permissions(role.getPermissions().stream()
                    .map(RolePermissionResponse::from)
                    .toList());
        }
        return builder.build();
    }
}