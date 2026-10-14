package com.monitoring.audit;

import com.monitoring.user.User;
import com.monitoring.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    @Transactional
    public void log(Long userId, String action, String entityType, Long entityId,
                    Map<String, Object> details, String ip) {
        User user = userId != null ? userRepository.findById(userId).orElse(null) : null;
        AuditLog entry = AuditLog.builder()
                .user(user)
                .action(action)
                .entityType(entityType)
                .entityId(entityId)
                .details(details)
                .ipAddress(ip)
                .build();
        auditLogRepository.save(entry);
    }

    public Page<AuditLog> find(Long userId, String action, String entityType,
                               Instant from, Instant to, Pageable pageable) {
        return auditLogRepository.findFiltered(userId, action, entityType, from, to, pageable);
    }
}
