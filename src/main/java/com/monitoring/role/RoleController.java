package com.monitoring.role;

import com.monitoring.role.dto.*;
import com.monitoring.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/roles")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class RoleController {

    private final AppRoleService appRoleService;
    private final PgRoleService pgRoleService;

    // ========== App-level roles ==========

    @GetMapping("/app")
    public List<AppRoleResponse> listAppRoles(@AuthenticationPrincipal UserPrincipal principal) {
        return appRoleService.list(principal);
    }

    @GetMapping("/app/{id}")
    public AppRoleResponse getAppRole(@PathVariable Long id,
                                       @AuthenticationPrincipal UserPrincipal principal) {
        return appRoleService.get(id, principal);
    }

    @PostMapping("/app")
    @ResponseStatus(HttpStatus.CREATED)
    public AppRoleResponse createAppRole(@Valid @RequestBody CreateRoleRequest req,
                                          @AuthenticationPrincipal UserPrincipal principal,
                                          HttpServletRequest http) {
        return appRoleService.create(req, principal, clientIp(http));
    }

    @DeleteMapping("/app/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAppRole(@PathVariable Long id,
                               @AuthenticationPrincipal UserPrincipal principal,
                               HttpServletRequest http) {
        appRoleService.delete(id, principal, clientIp(http));
    }

    @PutMapping("/app/{id}/permissions")
    public AppRoleResponse updatePermissions(@PathVariable Long id,
                                              @Valid @RequestBody UpdatePermissionsRequest req,
                                              @AuthenticationPrincipal UserPrincipal principal,
                                              HttpServletRequest http) {
        return appRoleService.updatePermissions(id, req, principal, clientIp(http));
    }

    @PostMapping("/app/{roleId}/users/{userId}")
    @ResponseStatus(HttpStatus.CREATED)
    public void assignRole(@PathVariable Long roleId, @PathVariable Long userId,
                            @AuthenticationPrincipal UserPrincipal principal,
                            HttpServletRequest http) {
        appRoleService.assignRoleToUser(roleId, userId, principal, clientIp(http));
    }

    @DeleteMapping("/app/{roleId}/users/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeRole(@PathVariable Long roleId, @PathVariable Long userId,
                            @AuthenticationPrincipal UserPrincipal principal,
                            HttpServletRequest http) {
        appRoleService.removeRoleFromUser(roleId, userId, principal, clientIp(http));
    }

    @GetMapping("/app/users/{userId}")
    public List<AppRoleResponse> getUserRoles(@PathVariable Long userId,
                                               @AuthenticationPrincipal UserPrincipal principal) {
        return appRoleService.getUserRoles(userId, principal);
    }

    // ========== PostgreSQL roles ==========

    @GetMapping("/pg")
    public List<PgRoleResponse> listPgRoles(@AuthenticationPrincipal UserPrincipal principal) {
        return pgRoleService.list(principal);
    }

    @PostMapping("/pg")
    @ResponseStatus(HttpStatus.CREATED)
    public PgRoleResponse createPgRole(@Valid @RequestBody CreatePgRoleRequest req,
                                        @AuthenticationPrincipal UserPrincipal principal,
                                        HttpServletRequest http) {
        return pgRoleService.create(req, principal, clientIp(http));
    }

    @DeleteMapping("/pg/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void dropPgRole(@PathVariable Long id,
                            @AuthenticationPrincipal UserPrincipal principal,
                            HttpServletRequest http) {
        pgRoleService.drop(id, principal, clientIp(http));
    }

    @PostMapping("/pg/{roleName}/grant")
    public void grantPrivilege(@PathVariable String roleName,
                                @Valid @RequestBody GrantPrivilegeRequest req,
                                @AuthenticationPrincipal UserPrincipal principal,
                                HttpServletRequest http) {
        pgRoleService.grant(roleName, req, principal, clientIp(http));
    }

    @PostMapping("/pg/{roleName}/revoke")
    public void revokePrivilege(@PathVariable String roleName,
                                 @Valid @RequestBody GrantPrivilegeRequest req,
                                 @AuthenticationPrincipal UserPrincipal principal,
                                 HttpServletRequest http) {
        pgRoleService.revoke(roleName, req, principal, clientIp(http));
    }

    @GetMapping("/pg/{roleName}/privileges")
    public PrivilegeInfoResponse getPrivileges(@PathVariable String roleName,
                                                @AuthenticationPrincipal UserPrincipal principal) {
        return pgRoleService.getPrivileges(roleName, principal);
    }

    private String clientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        return (xff != null && !xff.isBlank()) ? xff.split(",")[0].trim() : request.getRemoteAddr();
    }
}