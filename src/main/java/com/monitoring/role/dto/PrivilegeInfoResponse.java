package com.monitoring.role.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class PrivilegeInfoResponse {
    private String roleName;
    private List<TablePrivilege> privileges;

    @Data
    @Builder
    public static class TablePrivilege {
        private String tableName;
        private String privilegeType;
        private boolean grantable;
    }
}