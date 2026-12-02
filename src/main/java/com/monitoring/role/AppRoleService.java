package com.monitoring.role;

import com.monitoring.audit.AuditService;
import com.monitoring.common.ApiException;
import com.monitoring.role.dto.*;
import com.monitoring.security.UserPrincipal;
import com.monitoring.user.User;
import com.monitoring.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AppRoleService {

    private final AppRoleRepository appRoleRepository;
    private final UserRoleRepository userRoleRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final PermissionChecker permissionChecker;

    @Transactional(readOnly = true)
    public List<AppRoleResponse> list(UserPrincipal principal) {
        permissionChecker.requireRead(principal, "ROLES");
        // Fetch roles with permissions eagerly to avoid LazyInitializationException
        List<AppRole> roles = appRoleRepository.findAll();
        roles.forEach(r -> {
            if (r.getPermissions() != null) r.getPermissions().size();
        });
        return roles.stream()
                .map(AppRoleResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public AppRoleResponse get(Long id, UserPrincipal principal) {
        permissionChecker.requireRead(principal, "ROLES");
        AppRole role = findById(id);
        if (role.getPermissions() != null) role.getPermissions().size();
        return AppRoleResponse.from(role);
    }

    @Transactional
    public AppRoleResponse create(CreateRoleRequest req, UserPrincipal principal, String ip) {
        permissionChecker.requireCreate(principal, "ROLES");

        if (appRoleRepository.findByName(req.getName()).isPresent()) {
            throw new ApiException("Role already exists: " + req.getName(), HttpStatus.CONFLICT);
        }

        User creator = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ApiException("User not found", HttpStatus.NOT_FOUND));

        AppRole role = AppRole.builder()
                .name(req.getName())
                .description(req.getDescription())
                .system(false)
                .createdBy(creator)
                .build();
        role = appRoleRepository.save(role);

        auditService.log(principal.getId(), "ROLE_CREATE", "ROLE", role.getId(),
                Map.of("name", role.getName()), ip);

        return AppRoleResponse.from(role);
    }

    @Transactional
    public void delete(Long id, UserPrincipal principal, String ip) {
        permissionChecker.requireDelete(principal, "ROLES");
        AppRole role = findById(id);
        if (role.isSystem()) {
            throw new ApiException("Cannot delete system role: " + role.getName(), HttpStatus.BAD_REQUEST);
        }
        appRoleRepository.delete(role);

        auditService.log(principal.getId(), "ROLE_DELETE", "ROLE", id,
                Map.of("name", role.getName()), ip);
    }

    @Transactional
    public AppRoleResponse updatePermissions(Long roleId, UpdatePermissionsRequest req, UserPrincipal principal, String ip) {
        permissionChecker.requireUpdate(principal, "ROLES");

        if (!PermissionChecker.VALID_ENTITIES.contains(req.getEntity())) {
            throw new ApiException("Invalid entity: " + req.getEntity() + ". Valid: " + PermissionChecker.VALID_ENTITIES,
                    HttpStatus.BAD_REQUEST);
        }

        AppRole role = findById(roleId);

        // Find existing permission or create new
        RolePermission perm = role.getPermissions().stream()
                .filter(p -> p.getEntity().equals(req.getEntity()))
                .findFirst()
                .orElseGet(() -> {
                    RolePermission newPerm = RolePermission.builder()
                            .role(role)
                            .entity(req.getEntity())
                            .build();
                    role.getPermissions().add(newPerm);
                    return newPerm;
                });

        perm.setCanCreate(req.isCanCreate());
        perm.setCanRead(req.isCanRead());
        perm.setCanUpdate(req.isCanUpdate());
        perm.setCanDelete(req.isCanDelete());

        appRoleRepository.save(role);

        auditService.log(principal.getId(), "ROLE_UPDATE_PERMISSIONS", "ROLE", roleId,
                Map.of("entity", req.getEntity(), "canCreate", req.isCanCreate(),
                        "canRead", req.isCanRead(), "canUpdate", req.isCanUpdate(),
                        "canDelete", req.isCanDelete()), ip);

        return AppRoleResponse.from(role);
    }

    @Transactional
    public void assignRoleToUser(Long roleId, Long userId, UserPrincipal principal, String ip) {
        permissionChecker.requireUpdate(principal, "ROLES");

        AppRole role = findById(roleId);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException("User not found", HttpStatus.NOT_FOUND));

        if (userRoleRepository.existsByUserIdAndRoleId(userId, roleId)) {
            throw new ApiException("User already has this role", HttpStatus.CONFLICT);
        }

        UserRole userRole = UserRole.builder()
                .user(user)
                .role(role)
                .build();
        userRoleRepository.save(userRole);

        auditService.log(principal.getId(), "ROLE_ASSIGN", "USER", userId,
                Map.of("roleName", role.getName(), "login", user.getLogin()), ip);
    }

    @Transactional
    public void removeRoleFromUser(Long roleId, Long userId, UserPrincipal principal, String ip) {
        permissionChecker.requireUpdate(principal, "ROLES");

        AppRole role = findById(roleId);
        // Prevent removing last admin role
        if ("ADMIN".equals(role.getName())) {
            long adminCount = userRoleRepository.findByUserId(userId).stream()
                    .filter(ur -> "ADMIN".equals(ur.getRole().getName()))
                    .count();
            if (adminCount <= 1) {
                throw new ApiException("Cannot remove the last ADMIN role from user", HttpStatus.BAD_REQUEST);
            }
        }

        List<UserRole> userRoles = userRoleRepository.findByUserId(userId);
        userRoles.stream()
                .filter(ur -> ur.getRole().getId().equals(roleId))
                .findFirst()
                .ifPresent(userRoleRepository::delete);

        auditService.log(principal.getId(), "ROLE_REMOVE", "USER", userId,
                Map.of("roleName", role.getName()), ip);
    }

    @Transactional(readOnly = true)
    public List<AppRoleResponse> getUserRoles(Long userId, UserPrincipal principal) {
        permissionChecker.requireRead(principal, "ROLES");
        return userRoleRepository.findByUserId(userId).stream()
                .map(ur -> {
                    AppRole role = ur.getRole();
                    if (role.getPermissions() != null) role.getPermissions().size();
                    return AppRoleResponse.from(role);
                })
                .toList();
    }

    private AppRole findById(Long id) {
        return appRoleRepository.findById(id)
                .orElseThrow(() -> new ApiException("Role not found", HttpStatus.NOT_FOUND));
    }
}