package com.monitoring.config;

import com.monitoring.common.Role;
import com.monitoring.common.UserStatus;
import com.monitoring.user.User;
import com.monitoring.user.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        // Ensure admin has a known password: admin123
        userRepository.findByLogin("admin").ifPresentOrElse(admin -> {
            // Always reset to known password on startup for demo convenience
            admin.setPasswordHash(passwordEncoder.encode("admin123"));
            admin.setStatus(UserStatus.ACTIVE);
            admin.setRole(Role.ADMIN);
            userRepository.save(admin);
            log.info("Admin password set to 'admin123'");
        }, () -> {
            User admin = User.builder()
                    .login("admin")
                    .passwordHash(passwordEncoder.encode("admin123"))
                    .role(Role.ADMIN)
                    .status(UserStatus.ACTIVE)
                    .build();
            userRepository.save(admin);
            log.info("Created default admin / admin123");
        });
    }
}
