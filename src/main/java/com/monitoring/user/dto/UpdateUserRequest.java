package com.monitoring.user.dto;

import com.monitoring.common.Role;
import com.monitoring.common.UserStatus;
import lombok.Data;

@Data
public class UpdateUserRequest {
    private Role role;
    private UserStatus status;
}
