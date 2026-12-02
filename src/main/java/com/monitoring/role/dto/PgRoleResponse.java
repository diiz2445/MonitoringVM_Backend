package com.monitoring.role.dto;

import com.monitoring.role.ManagedPgRole;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class PgRoleResponse {
    private Long id;
    private String roleName;
    private Instant createdAt;
    private Long createdById;

    public static PgRoleResponse from(ManagedPgRole r) {
        return PgRoleResponse.builder()
                .id(r.getId())
                .roleName(r.getRoleName())
                .createdAt(r.getCreatedAt())
                .createdById(r.getCreatedBy() != null ? r.getCreatedBy().getId() : null)
                .build();
    }
}