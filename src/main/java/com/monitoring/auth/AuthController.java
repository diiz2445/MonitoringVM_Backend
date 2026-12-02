package com.monitoring.auth;

import com.monitoring.auth.dto.LoginRequest;
import com.monitoring.auth.dto.RefreshRequest;
import com.monitoring.auth.dto.TokenResponse;
import com.monitoring.security.UserPrincipal;
import com.monitoring.user.User;
import com.monitoring.user.UserRepository;
import com.monitoring.user.dto.UserResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final UserRepository userRepository;

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return authService.login(request, clientIp(http));
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request.getRefreshToken());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshRequest request,
                                       @AuthenticationPrincipal UserPrincipal principal,
                                       HttpServletRequest http) {
        authService.logout(request.getRefreshToken(),
                principal != null ? principal.getId() : null,
                clientIp(http));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    @Transactional(readOnly = true)
    public UserResponse me(@AuthenticationPrincipal UserPrincipal principal) {
        User user = userRepository.findById(principal.getId()).orElseThrow();
        // Initialize lazy collections
        if (user.getUserRoles() != null) {
            user.getUserRoles().size();
        }
        return UserResponse.from(user);
    }

    private String clientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
