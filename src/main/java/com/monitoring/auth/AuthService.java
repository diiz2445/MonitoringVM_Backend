package com.monitoring.auth;

import com.monitoring.audit.AuditService;
import com.monitoring.auth.dto.LoginRequest;
import com.monitoring.auth.dto.TokenResponse;
import com.monitoring.common.ApiException;
import com.monitoring.common.UserStatus;
import com.monitoring.security.JwtProvider;
import com.monitoring.security.UserPrincipal;
import com.monitoring.user.User;
import com.monitoring.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtProvider jwtProvider;
    private final AuditService auditService;

    @Transactional
    public TokenResponse login(LoginRequest request, String ip) {
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getLogin(), request.getPassword()));

        UserPrincipal principal = (UserPrincipal) auth.getPrincipal();
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ApiException("User not found", HttpStatus.UNAUTHORIZED));

        if (user.getStatus() == UserStatus.BLOCKED) {
            throw new ApiException("User is blocked", HttpStatus.FORBIDDEN);
        }

        user.setLastLoginAt(Instant.now());
        userRepository.save(user);

        String accessToken = jwtProvider.generateAccessToken(principal);
        String refreshValue = jwtProvider.generateRefreshTokenValue();

        RefreshToken rt = RefreshToken.builder()
                .user(user)
                .token(refreshValue)
                .expiresAt(jwtProvider.getRefreshExpiry())
                .revoked(false)
                .build();
        refreshTokenRepository.save(rt);

        auditService.log(user.getId(), "LOGIN", "USER", user.getId(), null, ip);

        return TokenResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshValue)
                .expiresIn(jwtProvider.getAccessTtlSeconds())
                .tokenType("Bearer")
                .build();
    }

    @Transactional
    public TokenResponse refresh(String refreshTokenValue) {
        RefreshToken rt = refreshTokenRepository.findByToken(refreshTokenValue)
                .orElseThrow(() -> new ApiException("Invalid refresh token", HttpStatus.UNAUTHORIZED));

        if (rt.isRevoked() || rt.getExpiresAt().isBefore(Instant.now())) {
            throw new ApiException("Refresh token expired or revoked", HttpStatus.UNAUTHORIZED);
        }

        User user = rt.getUser();
        if (user.getStatus() == UserStatus.BLOCKED) {
            throw new ApiException("User is blocked", HttpStatus.FORBIDDEN);
        }

        UserPrincipal principal = new UserPrincipal(user);
        String accessToken = jwtProvider.generateAccessToken(principal);

        return TokenResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshTokenValue)
                .expiresIn(jwtProvider.getAccessTtlSeconds())
                .tokenType("Bearer")
                .build();
    }

    @Transactional
    public void logout(String refreshTokenValue, Long userId, String ip) {
        refreshTokenRepository.findByToken(refreshTokenValue).ifPresent(rt -> {
            rt.setRevoked(true);
            refreshTokenRepository.save(rt);
        });
        auditService.log(userId, "LOGOUT", "USER", userId, null, ip);
    }
}
