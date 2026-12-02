-- Column-level encryption for real tables
-- 1. audit_log.details → pgcrypto (DB-level)
-- 2. metrics.created_at → AES-256-GCM (app-level)

-- Table 1: pgcrypto-encrypted copy of audit_log.details
CREATE TABLE audit_log_encrypted_pg (
    id                BIGSERIAL PRIMARY KEY,
    log_id            BIGINT       NOT NULL UNIQUE REFERENCES audit_log(id) ON DELETE CASCADE,
    details_encrypted TEXT         NOT NULL,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_enc_pg_log_id ON audit_log_encrypted_pg(log_id);
CREATE INDEX idx_audit_enc_pg_created ON audit_log_encrypted_pg(created_at DESC);

-- Table 2: app-level AES-encrypted copy of metrics.created_at
CREATE TABLE metrics_created_at_encrypted_app (
    id                     BIGSERIAL PRIMARY KEY,
    metric_id              BIGINT       NOT NULL UNIQUE REFERENCES metrics(id) ON DELETE CASCADE,
    created_at_ciphertext  TEXT         NOT NULL,
    iv                     VARCHAR(64)  NOT NULL,
    original               TIMESTAMPTZ,           -- plaintext for toggle display
    created_at             TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_metrics_enc_app_metric_id ON metrics_created_at_encrypted_app(metric_id);