package com.monitoring.user.dto;

import com.monitoring.common.Role;
import com.monitoring.common.UserStatus;
import com.monitoring.user.User;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class UserResponse {
    private Long id;
    private String login;
    private Role role;
    private UserStatus status;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant lastLoginAt;

    public static UserResponse from(User u) {
        return UserResponse.builder()
                .id(u.getId())
                .login(u.getLogin())
                .role(u.getRole())
                .status(u.getStatus())
                .createdAt(u.getCreatedAt())
                .updatedAt(u.getUpdatedAt())
                .lastLoginAt(u.getLastLoginAt())
                .build();
    }
}
