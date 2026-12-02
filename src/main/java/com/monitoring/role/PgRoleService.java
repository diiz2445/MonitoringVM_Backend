package com.monitoring.role;

import com.monitoring.audit.AuditService;
import com.monitoring.common.ApiException;
import com.monitoring.role.dto.*;
import com.monitoring.security.UserPrincipal;
import com.monitoring.user.User;
import com.monitoring.user.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class PgRoleService {

    private final ManagedPgRoleRepository managedPgRoleRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final PermissionChecker permissionChecker;
    private final JdbcTemplate jdbc;

    public List<PgRoleResponse> list(UserPrincipal principal) {
        permissionChecker.requireRead(principal, "ROLES");
        return managedPgRoleRepository.findAll().stream()
                .map(PgRoleResponse::from)
                .toList();
    }

    @Transactional
    public PgRoleResponse create(CreatePgRoleRequest req, UserPrincipal principal, String ip) {
        permissionChecker.requireCreate(principal, "ROLES");

        // Validate role name (alphanumeric + underscore only)
        if (!req.getRoleName().matches("^[a-zA-Z][a-zA-Z0-9_]*$")) {
            throw new ApiException("Invalid PostgreSQL role name. Use letters, digits, underscores only, starting with a letter.",
                    HttpStatus.BAD_REQUEST);
        }

        if (managedPgRoleRepository.existsByRoleName(req.getRoleName())) {
            throw new ApiException("PG role already managed: " + req.getRoleName(), HttpStatus.CONFLICT);
        }

        // CREATE ROLE via native SQL
        try {
            jdbc.execute("CREATE ROLE " + sanitize(req.getRoleName()) + " WITH LOGIN PASSWORD '" +
                    req.getPassword().replace("'", "''") + "'");
        } catch (Exception e) {
            log.error("Failed to create PG role {}: {}", req.getRoleName(), e.getMessage());
            throw new ApiException("Failed to create PostgreSQL role: " + e.getMessage(),
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }

        User creator = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ApiException("User not found", HttpStatus.NOT_FOUND));

        ManagedPgRole pgRole = ManagedPgRole.builder()
                .roleName(req.getRoleName())
                .createdBy(creator)
                .build();
        pgRole = managedPgRoleRepository.save(pgRole);

        auditService.log(principal.getId(), "PG_ROLE_CREATE", "ROLE", pgRole.getId(),
                Map.of("roleName", req.getRoleName()), ip);

        return PgRoleResponse.from(pgRole);
    }

    @Transactional
    public void drop(Long id, UserPrincipal principal, String ip) {
        permissionChecker.requireDelete(principal, "ROLES");
        ManagedPgRole pgRole = managedPgRoleRepository.findById(id)
                .orElseThrow(() -> new ApiException("PG role not found", HttpStatus.NOT_FOUND));

        try {
            jdbc.execute("DROP ROLE IF EXISTS " + sanitize(pgRole.getRoleName()));
        } catch (Exception e) {
            log.error("Failed to drop PG role {}: {}", pgRole.getRoleName(), e.getMessage());
            throw new ApiException("Failed to drop PostgreSQL role. It may have dependent objects: " + e.getMessage(),
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }

        managedPgRoleRepository.delete(pgRole);

        auditService.log(principal.getId(), "PG_ROLE_DROP", "ROLE", id,
                Map.of("roleName", pgRole.getRoleName()), ip);
    }

    @Transactional
    public void grant(String roleName, GrantPrivilegeRequest req, UserPrincipal principal, String ip) {
        permissionChecker.requireUpdate(principal, "ROLES");
        validatePgRoleManaged(roleName);
        executeGrant(roleName, req, false, principal, ip);
    }

    @Transactional
    public void revoke(String roleName, GrantPrivilegeRequest req, UserPrincipal principal, String ip) {
        permissionChecker.requireUpdate(principal, "ROLES");
        validatePgRoleManaged(roleName);
        executeGrant(roleName, req, true, principal, ip);
    }

    private void executeGrant(String roleName, GrantPrivilegeRequest req, boolean isRevoke,
                               UserPrincipal principal, String ip) {
        String action = isRevoke ? "REVOKE" : "GRANT";
        for (String priv : req.getPrivileges()) {
            String sql = action + " " + priv + " ON " + sanitize(req.getTableName()) +
                    " " + (isRevoke ? "FROM" : "TO") + " " + sanitize(roleName);
            try {
                jdbc.execute(sql);
            } catch (Exception e) {
                log.error("Failed to {} {} on {} for {}: {}", action, priv, req.getTableName(), roleName, e.getMessage());
                throw new ApiException("Failed to " + action.toLowerCase() + " privilege: " + e.getMessage(),
                        HttpStatus.INTERNAL_SERVER_ERROR);
            }
        }

        auditService.log(principal.getId(), isRevoke ? "PG_REVOKE" : "PG_GRANT", "ROLE", null,
                Map.of("roleName", roleName, "tableName", req.getTableName(),
                        "privileges", req.getPrivileges(), "action", action), ip);
    }

    public PrivilegeInfoResponse getPrivileges(String roleName, UserPrincipal principal) {
        permissionChecker.requireRead(principal, "ROLES");
        validatePgRoleManaged(roleName);

        List<PrivilegeInfoResponse.TablePrivilege> privileges = new ArrayList<>();
        try {
            List<Map<String, Object>> rows = jdbc.queryForList(
                    "SELECT table_schema, table_name, privilege_type, is_grantable " +
                    "FROM information_schema.table_privileges " +
                    "WHERE grantee = ? ORDER BY table_name, privilege_type",
                    roleName);

            for (Map<String, Object> row : rows) {
                String schema = (String) row.get("table_schema");
                String table = (String) row.get("table_name");
                privileges.add(PrivilegeInfoResponse.TablePrivilege.builder()
                        .tableName(schema + "." + table)
                        .privilegeType((String) row.get("privilege_type"))
                        .grantable("YES".equals(row.get("is_grantable")))
                        .build());
            }
        } catch (Exception e) {
            log.error("Failed to query privileges for {}: {}", roleName, e.getMessage());
            throw new ApiException("Failed to fetch privileges: " + e.getMessage(),
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }

        return PrivilegeInfoResponse.builder()
                .roleName(roleName)
                .privileges(privileges)
                .build();
    }

    private void validatePgRoleManaged(String roleName) {
        if (!managedPgRoleRepository.existsByRoleName(roleName)) {
            throw new ApiException("PostgreSQL role is not managed by this application: " + roleName,
                    HttpStatus.BAD_REQUEST);
        }
    }

    /**
     * Basic SQL injection prevention: only allow alphanumeric + underscore.
     * We already validate at creation, but double-check here.
     */
    private String sanitize(String name) {
        if (!name.matches("^[a-zA-Z][a-zA-Z0-9_]*$")) {
            throw new ApiException("Invalid identifier: " + name, HttpStatus.BAD_REQUEST);
        }
        return name;
    }
}