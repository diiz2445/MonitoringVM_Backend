package com.monitoring.role.dto;

import com.monitoring.role.RolePermission;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class RolePermissionResponse {
    private Long id;
    private String entity;
    private boolean canCreate;
    private boolean canRead;
    private boolean canUpdate;
    private boolean canDelete;

    public static RolePermissionResponse from(RolePermission p) {
        return RolePermissionResponse.builder()
                .id(p.getId())
                .entity(p.getEntity())
                .canCreate(p.isCanCreate())
                .canRead(p.isCanRead())
                .canUpdate(p.isCanUpdate())
                .canDelete(p.isCanDelete())
                .build();
    }
}