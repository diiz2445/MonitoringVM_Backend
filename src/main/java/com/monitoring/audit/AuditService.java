package com.monitoring.audit;

import com.monitoring.encryption.AuditColumnEncryptionService;
import com.monitoring.user.User;
import com.monitoring.user.UserRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.extern.slf4j.Slf4j;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;
    private final AuditColumnEncryptionService auditColumnEncryptionService;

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
        entry = auditLogRepository.save(entry);

        // DB-level encryption: encrypt the details JSON via pgcrypto
        try {
            auditColumnEncryptionService.encryptAndStore(entry.getId(), details, userId, ip);
        } catch (Exception e) {
            log.warn("Failed to encrypt audit details for log {}: {}", entry.getId(), e.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public Page<AuditLog> find(Long userId, String action, String entityType,
                               Instant from, Instant to, Pageable pageable) {
        // Build filters dynamically: passing nulls into "(:param IS NULL OR ...)" makes
        // PostgreSQL reject the query ("could not determine data type of parameter").
        Specification<AuditLog> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (userId != null) {
                predicates.add(cb.equal(root.get("user").get("id"), userId));
            }
            if (action != null && !action.isBlank()) {
                predicates.add(cb.equal(root.get("action"), action));
            }
            if (entityType != null && !entityType.isBlank()) {
                predicates.add(cb.equal(root.get("entityType"), entityType));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), to));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        Pageable sorted = pageable.getSort().isSorted()
                ? pageable
                : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                        Sort.by(Sort.Direction.DESC, "createdAt"));
        return auditLogRepository.findAll(spec, sorted);
    }
}
