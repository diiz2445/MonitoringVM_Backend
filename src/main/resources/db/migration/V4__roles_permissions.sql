-- Application-level roles (custom roles, not PostgreSQL roles)
CREATE TABLE app_roles (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(50)  NOT NULL UNIQUE,
    description TEXT,
    is_system   BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by  BIGINT       REFERENCES users(id) ON DELETE SET NULL
);

-- Permissions per role per entity type
CREATE TABLE role_permissions (
    id          BIGSERIAL PRIMARY KEY,
    role_id     BIGINT      NOT NULL REFERENCES app_roles(id) ON DELETE CASCADE,
    entity      VARCHAR(50) NOT NULL,
    can_create  BOOLEAN     NOT NULL DEFAULT FALSE,
    can_read    BOOLEAN     NOT NULL DEFAULT FALSE,
    can_update  BOOLEAN     NOT NULL DEFAULT FALSE,
    can_delete  BOOLEAN     NOT NULL DEFAULT FALSE,
    UNIQUE (role_id, entity)
);

CREATE INDEX idx_role_permissions_role ON role_permissions(role_id);

-- Many-to-many: users <-> app_roles
CREATE TABLE user_roles (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role_id     BIGINT NOT NULL REFERENCES app_roles(id) ON DELETE CASCADE,
    UNIQUE (user_id, role_id)
);

CREATE INDEX idx_user_roles_user ON user_roles(user_id);
CREATE INDEX idx_user_roles_role ON user_roles(role_id);

-- Track PostgreSQL roles created via GUI (managed roles, real PG accounts)
CREATE TABLE managed_pg_roles (
    id          BIGSERIAL PRIMARY KEY,
    role_name   VARCHAR(63) NOT NULL UNIQUE,
    created_by  BIGINT      REFERENCES users(id) ON DELETE SET NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Seed default roles: ADMIN (system) and USER (system)
INSERT INTO app_roles (name, description, is_system) VALUES
('ADMIN', 'Full access to all features', true),
('USER', 'Can view dashboards and metrics, manage own resources', true);

-- ADMIN gets full permissions on all entities
INSERT INTO role_permissions (role_id, entity, can_create, can_read, can_update, can_delete)
SELECT r.id, e.entity, true, true, true, true
FROM app_roles r
CROSS JOIN (VALUES ('METRICS'), ('DASHBOARDS'), ('USERS'), ('AUDIT'), ('ENCRYPTION'), ('BACKUP'), ('ROLES')) AS e(entity)
WHERE r.name = 'ADMIN';

-- USER gets read-only on METRICS and DASHBOARDS
INSERT INTO role_permissions (role_id, entity, can_create, can_read, can_update, can_delete)
SELECT r.id, e.entity, e.can_create, e.can_read, e.can_update, e.can_delete
FROM app_roles r
CROSS JOIN (VALUES
    ('METRICS',    false, true,  false, false),
    ('DASHBOARDS', true,  true,  true,  true),
    ('USERS',      false, false, false, false),
    ('AUDIT',      false, false, false, false),
    ('ENCRYPTION', false, false, false, false),
    ('BACKUP',     false, false, false, false),
    ('ROLES',      false, false, false, false)
) AS e(entity, can_create, can_read, can_update, can_delete)
WHERE r.name = 'USER';

-- Assign existing users to default roles (if any)
INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id
FROM users u, app_roles r
WHERE u.role = r.name::text::varchar
ON CONFLICT DO NOTHING;