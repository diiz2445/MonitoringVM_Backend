package com.monitoring.user.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.monitoring.common.Role;
import com.monitoring.common.UserStatus;
import com.monitoring.user.User;
import lombok.Builder;
import lombok.Data;
import org.hibernate.Hibernate;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UserResponse {
    private Long id;
    private String login;
    private Role role;
    private UserStatus status;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant lastLoginAt;
    private List<Long> roleIds;
    private List<String> roleNames;

    public static UserResponse from(User u) {
        UserResponseBuilder builder = UserResponse.builder()
                .id(u.getId())
                .login(u.getLogin())
                .role(u.getRole())
                .status(u.getStatus())
                .createdAt(u.getCreatedAt())
                .updatedAt(u.getUpdatedAt())
                .lastLoginAt(u.getLastLoginAt());
        // Only touch the lazy collection when it is actually initialized (inside a transaction).
        // This prevents LazyInitializationException in non-transactional callers.
        if (u.getUserRoles() != null && Hibernate.isInitialized(u.getUserRoles())
                && !u.getUserRoles().isEmpty()) {
            builder.roleIds(u.getUserRoles().stream()
                    .map(ur -> ur.getRole().getId())
                    .collect(Collectors.toList()));
            builder.roleNames(u.getUserRoles().stream()
                    .map(ur -> ur.getRole().getName())
                    .collect(Collectors.toList()));
        }
        return builder.build();
    }
}