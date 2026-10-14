package com.monitoring.user;

import com.monitoring.common.Role;
import com.monitoring.common.UserStatus;
import com.monitoring.security.UserPrincipal;
import com.monitoring.user.dto.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping
    public Page<UserResponse> list(
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return userService.list(role, status, PageRequest.of(page, size));
    }

    @GetMapping("/{id}")
    public UserResponse get(@PathVariable Long id) {
        return userService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@Valid @RequestBody CreateUserRequest req,
                               @AuthenticationPrincipal UserPrincipal principal,
                               HttpServletRequest http) {
        return userService.create(req, principal.getId(), clientIp(http));
    }

    @PutMapping("/{id}")
    public UserResponse update(@PathVariable Long id,
                               @RequestBody UpdateUserRequest req,
                               @AuthenticationPrincipal UserPrincipal principal,
                               HttpServletRequest http) {
        return userService.update(id, req, principal.getId(), clientIp(http));
    }

    @PostMapping("/{id}/reset-password")
    public ResponseEntity<?> resetPassword(@PathVariable Long id,
                                           @Valid @RequestBody ResetPasswordRequest req,
                                           @AuthenticationPrincipal UserPrincipal principal,
                                           HttpServletRequest http) {
        userService.resetPassword(id, req, principal.getId(), clientIp(http));
        return ResponseEntity.ok().body(java.util.Map.of("message", "Password has been reset"));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id,
                       @AuthenticationPrincipal UserPrincipal principal,
                       HttpServletRequest http) {
        userService.delete(id, principal.getId(), clientIp(http));
    }

    private String clientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        return (xff != null && !xff.isBlank()) ? xff.split(",")[0].trim() : request.getRemoteAddr();
    }
}
