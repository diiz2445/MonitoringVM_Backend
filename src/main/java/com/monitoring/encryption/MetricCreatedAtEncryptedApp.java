package com.monitoring.encryption;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "metrics_created_at_encrypted_app")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MetricCreatedAtEncryptedApp {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "metric_id", nullable = false, unique = true)
    private Long metricId;

    @Column(name = "created_at_ciphertext", nullable = false, columnDefinition = "TEXT")
    private String createdAtCiphertext;

    @Column(name = "iv", nullable = false, length = 64)
    private String iv;

    @Column(name = "original")
    private Instant original;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}