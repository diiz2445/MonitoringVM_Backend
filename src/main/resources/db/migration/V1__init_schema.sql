-- Users
CREATE TABLE users (
    id              BIGSERIAL PRIMARY KEY,
    login           VARCHAR(50)  NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    role            VARCHAR(20)  NOT NULL CHECK (role IN ('ADMIN', 'USER')),
    status          VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'BLOCKED')),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    last_login_at   TIMESTAMPTZ
);

-- Refresh tokens
CREATE TABLE refresh_tokens (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token       VARCHAR(512) NOT NULL UNIQUE,
    expires_at  TIMESTAMPTZ  NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    revoked     BOOLEAN      NOT NULL DEFAULT FALSE
);

CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens(user_id);
CREATE INDEX idx_refresh_tokens_token ON refresh_tokens(token);

-- Metrics definition
CREATE TABLE metrics (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL UNIQUE,
    description TEXT,
    script      TEXT         NOT NULL,
    unit        VARCHAR(30),
    value_type  VARCHAR(20)  NOT NULL CHECK (value_type IN ('GAUGE', 'COUNTER')),
    json_path   VARCHAR(255) NOT NULL,
    is_system   BOOLEAN      NOT NULL DEFAULT FALSE,
    is_active   BOOLEAN      NOT NULL DEFAULT TRUE,
    created_by  BIGINT       REFERENCES users(id) ON DELETE SET NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_metrics_created_by ON metrics(created_by);
CREATE INDEX idx_metrics_is_active ON metrics(is_active);

-- Metric values (time-series)
CREATE TABLE metric_values (
    id           BIGSERIAL PRIMARY KEY,
    metric_id    BIGINT       NOT NULL REFERENCES metrics(id) ON DELETE CASCADE,
    value        DOUBLE PRECISION NOT NULL,
    collected_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    labels       JSONB        DEFAULT '{}'::jsonb
);

CREATE INDEX idx_metric_values_metric_collected ON metric_values(metric_id, collected_at DESC);

-- Dashboards
CREATE TABLE dashboards (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(150) NOT NULL,
    description TEXT,
    is_system   BOOLEAN      NOT NULL DEFAULT FALSE,
    owner_id    BIGINT       REFERENCES users(id) ON DELETE SET NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_dashboards_owner ON dashboards(owner_id);

-- Dashboard widgets
CREATE TABLE dashboard_widgets (
    id           BIGSERIAL PRIMARY KEY,
    dashboard_id BIGINT       NOT NULL REFERENCES dashboards(id) ON DELETE CASCADE,
    title        VARCHAR(150) NOT NULL,
    widget_type  VARCHAR(20)  NOT NULL CHECK (widget_type IN ('GRAPH', 'TABLE')),
    metric_ids   BIGINT[]     NOT NULL,
    position_x   INT          NOT NULL DEFAULT 0,
    position_y   INT          NOT NULL DEFAULT 0,
    width        INT          NOT NULL DEFAULT 6,
    height       INT          NOT NULL DEFAULT 4,
    settings     JSONB        DEFAULT '{}'::jsonb,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_dashboard_widgets_dashboard ON dashboard_widgets(dashboard_id);

-- Audit log
CREATE TABLE audit_log (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT       REFERENCES users(id) ON DELETE SET NULL,
    action      VARCHAR(50)  NOT NULL,
    entity_type VARCHAR(50),
    entity_id   BIGINT,
    details     JSONB        DEFAULT '{}'::jsonb,
    ip_address  VARCHAR(45),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_log_user ON audit_log(user_id);
CREATE INDEX idx_audit_log_action ON audit_log(action);
CREATE INDEX idx_audit_log_created ON audit_log(created_at DESC);
