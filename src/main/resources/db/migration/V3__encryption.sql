-- pgcrypto for DB-level encryption
CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- Persistent encryption keys (wrapped by master key from app config)
CREATE TABLE encryption_keys (
    id            BIGSERIAL PRIMARY KEY,
    type          VARCHAR(20)  NOT NULL UNIQUE CHECK (type IN ('APP', 'PGCRYPTO')),
    key_encrypted TEXT         NOT NULL,
    key_hint      VARCHAR(32),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_by    BIGINT       REFERENCES users(id) ON DELETE SET NULL
);

-- App-level AES encrypted values
CREATE TABLE metric_values_encrypted_app (
    id               BIGSERIAL PRIMARY KEY,
    value_ciphertext TEXT         NOT NULL,
    iv               VARCHAR(64)  NOT NULL,
    collected_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    labels           JSONB        DEFAULT '{}'::jsonb
);

CREATE INDEX idx_enc_app_collected ON metric_values_encrypted_app(collected_at DESC);

-- pgcrypto encrypted values
CREATE TABLE metric_values_encrypted_pg (
    id               BIGSERIAL PRIMARY KEY,
    value_ciphertext TEXT         NOT NULL,
    collected_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    labels           JSONB        DEFAULT '{}'::jsonb
);

CREATE INDEX idx_enc_pg_collected ON metric_values_encrypted_pg(collected_at DESC);
