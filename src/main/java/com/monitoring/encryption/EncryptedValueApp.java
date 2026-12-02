package com.monitoring.encryption;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;

@Entity
@Table(name = "metric_values_encrypted_app")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EncryptedValueApp {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "value_ciphertext", nullable = false, columnDefinition = "TEXT")
    private String valueCiphertext;

    @Column(nullable = false, length = 64)
    private String iv;

    @Column(name = "collected_at", nullable = false)
    private Instant collectedAt;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> labels;
}
