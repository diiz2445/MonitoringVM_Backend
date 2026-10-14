package com.monitoring.user.dto;

import com.monitoring.common.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateUserRequest {
    @NotBlank @Size(min = 3, max = 50)
    private String login;

    @NotBlank @Size(min = 6)
    private String password;

    @NotNull
    private Role role;
}
