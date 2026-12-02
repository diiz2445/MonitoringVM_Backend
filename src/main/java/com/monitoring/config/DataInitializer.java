package com.monitoring.config;

import com.monitoring.common.Role;
import com.monitoring.common.UserStatus;
import com.monitoring.common.ValueType;
import com.monitoring.common.WidgetType;
import com.monitoring.dashboard.Dashboard;
import com.monitoring.dashboard.DashboardRepository;
import com.monitoring.dashboard.DashboardWidget;
import com.monitoring.dashboard.DashboardWidgetRepository;
import com.monitoring.metric.definition.Metric;
import com.monitoring.metric.definition.MetricRepository;
import com.monitoring.role.AppRole;
import com.monitoring.role.AppRoleRepository;
import com.monitoring.role.UserRole;
import com.monitoring.role.UserRoleRepository;
import com.monitoring.user.User;
import com.monitoring.user.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final MetricRepository metricRepository;
    private final DashboardRepository dashboardRepository;
    private final DashboardWidgetRepository widgetRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppRoleRepository appRoleRepository;
    private final UserRoleRepository userRoleRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        User admin = ensureAdmin();
        seedSystemMetrics();
        seedSystemDashboard(admin);
        seedDemoUsers();
    }

    private User ensureAdmin() {
        return userRepository.findByLogin("admin").map(admin -> {
            admin.setPasswordHash(passwordEncoder.encode("admin123"));
            admin.setStatus(UserStatus.ACTIVE);
            admin.setRole(Role.ADMIN);
            userRepository.save(admin);
            assignDefaultRole(admin, "ADMIN");
            log.info("Admin password set to 'admin123'");
            return admin;
        }).orElseGet(() -> {
            User admin = User.builder()
                    .login("admin")
                    .passwordHash(passwordEncoder.encode("admin123"))
                    .role(Role.ADMIN)
                    .status(UserStatus.ACTIVE)
                    .build();
            admin = userRepository.save(admin);
            assignDefaultRole(admin, "ADMIN");
            log.info("Created default admin / admin123");
            return admin;
        });
    }

    private void assignDefaultRole(User user, String roleName) {
        if (!userRoleRepository.findByUserId(user.getId()).stream()
                .anyMatch(ur -> ur.getRole().getName().equals(roleName))) {
            appRoleRepository.findByName(roleName).ifPresent(role -> {
                userRoleRepository.save(UserRole.builder().user(user).role(role).build());
            });
        }
    }

    private void seedSystemMetrics() {
        if (metricRepository.count() > 0) {
            log.info("Metrics already present: {}", metricRepository.count());
            return;
        }

        // Cross-platform demo scripts (work on Windows/Linux/macOS via bash/echo)
        List<Metric> metrics = List.of(
                metric("cpu_usage", "CPU usage percent",
                        "echo '{\"value\": 12.5}'", "%"),
                metric("ram_used_percent", "RAM used percent",
                        "echo '{\"value\": 45.2}'", "%"),
                metric("disk_used_percent", "Disk used percent",
                        "echo '{\"value\": 67.0}'", "%"),
                metric("load_average_1m", "Load average 1 minute",
                        "echo '{\"value\": 0.85}'", ""),
                metric("uptime_seconds", "System uptime in seconds",
                        "echo '{\"value\": 86400}'", "s")
        );
        metricRepository.saveAll(metrics);
        log.info("Seeded {} system metrics", metrics.size());
    }

    private Metric metric(String name, String description, String script, String unit) {
        return Metric.builder()
                .name(name)
                .description(description)
                .script(script)
                .unit(unit)
                .valueType(ValueType.GAUGE)
                .jsonPath("$.value")
                .system(true)
                .active(true)
                .build();
    }

    private void seedSystemDashboard(User admin) {
        if (dashboardRepository.count() > 0) {
            return;
        }
        List<Metric> metrics = metricRepository.findAll();
        if (metrics.isEmpty()) {
            return;
        }

        Dashboard dashboard = Dashboard.builder()
                .name("System Overview")
                .description("Built-in system metrics dashboard")
                .system(true)
                .owner(admin)
                .build();
        dashboard = dashboardRepository.save(dashboard);

        int x = 0;
        for (Metric m : metrics) {
            DashboardWidget w = DashboardWidget.builder()
                    .dashboard(dashboard)
                    .title(m.getName())
                    .widgetType(WidgetType.GRAPH)
                    .metricIds(List.of(m.getId()))
                    .positionX(x % 12)
                    .positionY((x / 12) * 4)
                    .width(6)
                    .height(4)
                    .settings(Map.of())
                    .build();
            widgetRepository.save(w);
            x += 6;
        }
        log.info("Seeded system dashboard with {} widgets", metrics.size());
    }

    private void seedDemoUsers() {
        if (userRepository.findByLogin("user1").isPresent()) {
            return;
        }
        String[] demoUsers = {"user1", "user2"};
        for (String login : demoUsers) {
            User u = User.builder()
                    .login(login)
                    .passwordHash(passwordEncoder.encode("pass123"))
                    .role(Role.USER)
                    .status(UserStatus.ACTIVE)
                    .build();
            u = userRepository.save(u);
            assignDefaultRole(u, "USER");
            log.info("Created demo user {} / pass123", login);
        }
    }
}
