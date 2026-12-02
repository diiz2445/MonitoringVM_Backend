package com.monitoring.role;

import com.monitoring.common.ApiException;
import com.monitoring.common.Role;
import com.monitoring.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Checks application-level permissions for the current user.
 * ADMIN built-in role always returns true for all checks.
 * Custom roles are checked against role_permissions table.
 */
@Component
@RequiredArgsConstructor
public class PermissionChecker {

    private final AppRoleRepository appRoleRepository;
    private final UserRoleRepository userRoleRepository;

    /**
     * Current valid entity types. Must match the 'entity' column in role_permissions.
     */
    public static final Set<String> VALID_ENTITIES = Set.of(
            "METRICS", "DASHBOARDS", "USERS", "AUDIT", "ENCRYPTION", "BACKUP", "ROLES"
    );

    public void requireCreate(UserPrincipal principal, String entity) {
        if (!can(principal, entity, "CREATE")) {
            throw new ApiException("Access denied: no CREATE permission on " + entity, HttpStatus.FORBIDDEN);
        }
    }

    public void requireRead(UserPrincipal principal, String entity) {
        if (!can(principal, entity, "READ")) {
            throw new ApiException("Access denied: no READ permission on " + entity, HttpStatus.FORBIDDEN);
        }
    }

    public void requireUpdate(UserPrincipal principal, String entity) {
        if (!can(principal, entity, "UPDATE")) {
            throw new ApiException("Access denied: no UPDATE permission on " + entity, HttpStatus.FORBIDDEN);
        }
    }

    public void requireDelete(UserPrincipal principal, String entity) {
        if (!can(principal, entity, "DELETE")) {
            throw new ApiException("Access denied: no DELETE permission on " + entity, HttpStatus.FORBIDDEN);
        }
    }

    public boolean canCreate(UserPrincipal principal, String entity) { return can(principal, entity, "CREATE"); }
    public boolean canRead(UserPrincipal principal, String entity)   { return can(principal, entity, "READ"); }
    public boolean canUpdate(UserPrincipal principal, String entity) { return can(principal, entity, "UPDATE"); }
    public boolean canDelete(UserPrincipal principal, String entity) { return can(principal, entity, "DELETE"); }

    private boolean can(UserPrincipal principal, String entity, String action) {
        // Built-in ADMIN bypasses permission checks
        if (principal.getRole() == Role.ADMIN) {
            return true;
        }

        // Built-in USER role grants a fixed ACL (read METRICS, manage own DASHBOARDS).
        // It must NOT short-circuit custom roles: permissions are OR-ed across every role the
        // user has, so a custom role can grant extra rights on top of (or instead of) USER.
        List<UserRole> userRoles = userRoleRepository.findByUserId(principal.getId());
        boolean hasBuiltInUser = false;
        for (UserRole ur : userRoles) {
            if (ur.getRole().isSystem() && "USER".equals(ur.getRole().getName())) {
                hasBuiltInUser = true;
                break;
            }
        }
        if (hasBuiltInUser) {
            boolean builtIn = switch (entity) {
                case "METRICS" -> "READ".equals(action);
                case "DASHBOARDS" -> true; // CREATE/UPDATE/DELETE allowed (own resources)
                default -> false;
            };
            if (builtIn) return true;
        }

        // Custom / seeded roles: query role_permissions and allow if any grants the action.
        List<RolePermission> perms = appRoleRepository.findPermissionsByUserIdAndEntity(principal.getId(), entity);
        for (RolePermission p : perms) {
            boolean ok = switch (action) {
                case "CREATE" -> p.isCanCreate();
                case "READ"   -> p.isCanRead();
                case "UPDATE" -> p.isCanUpdate();
                case "DELETE" -> p.isCanDelete();
                default -> false;
            };
            if (ok) return true;
        }
        return false;
    }
}