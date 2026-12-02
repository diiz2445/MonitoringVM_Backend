package com.monitoring.user;

import com.monitoring.audit.AuditService;
import com.monitoring.auth.RefreshTokenRepository;
import com.monitoring.common.ApiException;
import com.monitoring.common.Role;
import com.monitoring.common.UserStatus;
import com.monitoring.role.AppRole;
import com.monitoring.role.AppRoleRepository;
import com.monitoring.role.UserRole;
import com.monitoring.role.UserRoleRepository;
import com.monitoring.user.dto.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final AppRoleRepository appRoleRepository;
    private final UserRoleRepository userRoleRepository;

    @Transactional(readOnly = true)
    public Page<UserResponse> list(Role role, UserStatus status, Pageable pageable) {
        Page<User> page;
        if (role != null && status != null) {
            page = userRepository.findByRoleAndStatus(role, status, pageable);
        } else if (role != null) {
            page = userRepository.findByRole(role, pageable);
        } else if (status != null) {
            page = userRepository.findByStatus(status, pageable);
        } else {
            page = userRepository.findAll(pageable);
        }
        // Force-initialize batched lazy collections inside the transaction
        page.getContent().forEach(u -> {
            if (u.getUserRoles() != null) u.getUserRoles().size();
        });
        return page.map(UserResponse::from);
    }

    @Transactional(readOnly = true)
    public UserResponse get(Long id) {
        User user = find(id);
        if (user.getUserRoles() != null) user.getUserRoles().size();
        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse create(CreateUserRequest req, Long actorId, String ip) {
        if (userRepository.existsByLogin(req.getLogin())) {
            throw new ApiException("Login already exists", HttpStatus.CONFLICT);
        }
        Role userRole = req.getRole();
        String roleName = userRole.name();
        User user = User.builder()
                .login(req.getLogin())
                .passwordHash(passwordEncoder.encode(req.getPassword()))
                .role(userRole)
                .status(UserStatus.ACTIVE)
                .build();
        user = userRepository.save(user);

        // Auto-assign default app role matching the legacy role field
        final User savedUser = user;
        UserResponse response = UserResponse.from(user);
        appRoleRepository.findByName(roleName).ifPresent(role -> {
            UserRole ur = UserRole.builder().user(savedUser).role(role).build();
            userRoleRepository.save(ur);
            response.setRoleIds(List.of(role.getId()));
            response.setRoleNames(List.of(role.getName()));
        });

        auditService.log(actorId, "USER_CREATE", "USER", user.getId(), null, ip);
        return response;
    }

    @Transactional
    public UserResponse update(Long id, UpdateUserRequest req, Long actorId, String ip) {
        User user = find(id);

        if (req.getRole() != null && req.getRole() != user.getRole()) {
            if (user.getRole() == Role.ADMIN && req.getRole() == Role.USER) {
                ensureNotLastAdmin(user.getId());
            }
            user.setRole(req.getRole());
        }
        if (req.getStatus() != null && req.getStatus() != user.getStatus()) {
            if (req.getStatus() == UserStatus.BLOCKED && user.getId().equals(actorId)) {
                throw new ApiException("Cannot block yourself", HttpStatus.CONFLICT);
            }
            user.setStatus(req.getStatus());
            if (req.getStatus() == UserStatus.BLOCKED) {
                refreshTokenRepository.revokeAllByUserId(user.getId());
            }
        }
        user = userRepository.save(user);
        if (user.getUserRoles() != null) user.getUserRoles().size();
        auditService.log(actorId, "USER_UPDATE", "USER", user.getId(), null, ip);
        return UserResponse.from(user);
    }

    @Transactional
    public void resetPassword(Long id, ResetPasswordRequest req, Long actorId, String ip) {
        User user = find(id);
        user.setPasswordHash(passwordEncoder.encode(req.getNewPassword()));
        userRepository.save(user);
        refreshTokenRepository.revokeAllByUserId(user.getId());
        auditService.log(actorId, "PASSWORD_RESET", "USER", user.getId(), null, ip);
    }

    @Transactional
    public void delete(Long id, Long actorId, String ip) {
        if (id.equals(actorId)) {
            throw new ApiException("Cannot delete yourself", HttpStatus.CONFLICT);
        }
        User user = find(id);
        if (user.getRole() == Role.ADMIN) {
            ensureNotLastAdmin(user.getId());
        }
        userRepository.delete(user);
        auditService.log(actorId, "USER_DELETE", "USER", id, null, ip);
    }

    private User find(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ApiException("User not found", HttpStatus.NOT_FOUND));
    }

    private void ensureNotLastAdmin(Long excludeId) {
        long admins = userRepository.countByRoleAndStatus(Role.ADMIN, UserStatus.ACTIVE);
        User target = userRepository.findById(excludeId).orElse(null);
        if (target != null && target.getRole() == Role.ADMIN && target.getStatus() == UserStatus.ACTIVE && admins <= 1) {
            throw new ApiException("Cannot remove the last active administrator", HttpStatus.CONFLICT);
        }
    }
}
