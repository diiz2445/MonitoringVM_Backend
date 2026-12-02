# MonitoringVM Backend — agent notes

Spring Boot 3.3.5 / Java 21 / Maven / PostgreSQL + Flyway. Single module, root package `com.monitoring`;
MVP of a server-load monitoring system. Companion SPA: `../MonitoringVM_Frontend` (separate git repo).

See `README.md` for the feature list and package layout. Notes below are the traps that are not obvious.

## Toolchain (verified quirks)

- Default `java` on PATH is JDK 17, but the build targets 21. Export JDK 21 first or Maven fails:
  `$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'`
- There is **no Maven wrapper**: `mvnw`/`mvnw.cmd` do not exist and `mvn` is not on PATH, so README's
  `./mvnw ...` commands do not work. Use IDEA's bundled Maven:
  `& 'C:\Program Files\JetBrains\IntelliJ IDEA 2026.2.1\plugins\maven-plugin\lib\maven3\bin\mvn.cmd' <goals>`
  (the version segment changes when IDEA updates).
- Metric scripts always run as `bash -c <script>` (`metric/collector/ScriptExecutor`), on every OS.
  Here `bash` is MSYS2 (`C:\msys64\usr\bin\bash.exe`); without bash all collection fails.

## Commands

- Compile (fast verification): `...\mvn.cmd -B -DskipTests compile`
- Run: `...\mvn.cmd spring-boot:run` (default profile, needs PostgreSQL; on this machine a local
  PostgreSQL 18 service already listens on 5432 with database/user `monitoring`/`monitoring` and an
  initialized Flyway history, so `docker compose up -d` is normally not needed. Flyway warns that PG 18
  is newer than its supported version — harmless here.)
- Do **not** rely on the `dev` (H2) profile: it currently fails during schema creation
  (`bigint[*][]` DDL for `metric_ids`, reserved column `value`, `enum` type) and then dies in
  `DataInitializer` with "dashboard_widgets not found". PostgreSQL is the only working target.
- There is no `src/test` and no test configuration — `mvn test` proves nothing. Verify by compiling and
  calling the API (Swagger at `/swagger-ui.html`, login `admin` / `admin123`).

## Database and schema

- Default profile: Flyway owns the schema (`src/main/resources/db/migration/V*.sql`) with
  `ddl-auto: validate`. Any entity change needs a matching new migration (`V4__...`), or startup fails
  validation. Never edit an applied migration.
- `dev` profile: H2 in-memory, Flyway disabled, `ddl-auto=create-drop` — schema is generated from the
  entities, so it never exercises migrations. A green `dev` boot would not prove a migration works
  (and today it does not boot at all; see Commands).
- Seed data exists twice: `V2__seed_data.sql` (used on PostgreSQL) and `config/DataInitializer`
  (runs everywhere). Keep both consistent; on PostgreSQL V2 wins because DataInitializer skips non-empty tables.
- V2's Linux metric scripts lose their nested quotes in SQL (e.g. `echo '{value: '$(top ...`), so the
  collector logs "Script error" for seeded metrics right after startup. That is bad seed data, not a
  regression from your change.
- `DataInitializer` resets `admin` to `admin123` on **every** startup, so a changed admin password does not
  survive a restart.
- pgcrypto encryption requires real PostgreSQL; it returns 503 on H2.

## Conventions and safety

- Errors: throw `ApiException(message, status)`; `GlobalExceptionHandler` returns `ErrorResponse` with a
  `message` field (the frontend displays it). Bean-validation failures return 400 + `fieldErrors`.
- Mutating admin actions are audited through `AuditService.log(userId, ACTION, ENTITY_TYPE, entityId, details, ip)`;
  the table is `audit_log` (singular).
- Authorization: `/api/users/**` and `/api/audit/**` are ADMIN-only in `config/SecurityConfig`, and the
  encryption/backup controllers use `@PreAuthorize("hasRole('ADMIN')")`. Public: `/api/auth/login`,
  `/api/auth/refresh`, Swagger, `/actuator/health`. Add new protected rules in `SecurityConfig`, not only in controllers.
- JPA `open-in-view` is off: load lazy associations inside transactional service methods and return DTOs
  (controllers do not expose entities).
- Lombok `@Builder` ignores field initializers (`status`, `system`, `active`, `positionX`, ...). Set those
  explicitly when building; the compiler emits warnings about exactly this.
- Secrets come from env: `JWT_SECRET`, `ENCRYPTION_MASTER_KEY`. Changing `ENCRYPTION_MASTER_KEY` makes
  existing `encryption_keys` rows undecryptable ("master key mismatch").
- `POST /api/backup/import` **deletes and re-inserts all data** (users, metrics, dashboards, values, audit, keys)
  and drops refresh tokens. Treat it as destructive; never run it against data you need.
  Server-side backup paths are confined to `monitoring.backup.base-dir` (`./data/backups`, gitignored) by
  `BackupPathValidator` — do not weaken that check.
- Frontend DTO types are hand-written in `../MonitoringVM_Frontend/src/types/api.ts`; update them whenever
  backend request/response DTOs change.

## Role & permissions system (V4 migration, `com.monitoring.role`)

Added in MVP v2 via the TZ_Roles_Permissions_Module spec. Two tiers:

### Application-level roles

- **Tables:** `app_roles` (custom role definitions), `role_permissions` (per-entity CRUD flags),
  `user_roles` (many-to-many users ↔ roles).
- **Built-in roles** `ADMIN` (full access to all 7 entity types) and `USER` (read METRICS, full DASHBOARDS,
  nothing on USERS/AUDIT/ENCRYPTION/BACKUP/ROLES) are created by `V4__roles_permissions.sql`.
- **New roles** can be created via `POST /api/roles/app` (name, description, later assign permissions).
- **Permissions** are entity-level CRUD switches: METRICS, DASHBOARDS, USERS, AUDIT, ENCRYPTION, BACKUP, ROLES.
  Toggled via `PUT /api/roles/app/{id}/permissions`.
- **User assignment:** `POST/DELETE /api/roles/app/{roleId}/users/{userId}`.
- **Enforcement:** `PermissionChecker` (spring `@Component`) checks entity+action against both the legacy
  `users.role` field (ADMIN bypasses everything) and the role_permissions table. Use `requireRead/Create/Update/Delete`
  in service methods. The built-in USER role logic mirrors the old hardcoded ACL.
- **OR semantics:** a user's permissions are OR-ed across *all* their roles. The built-in USER role grants
  read METRICS + full DASHBOARDS but no longer short-circuits custom roles, so a custom role can add rights.
- **Wired into:** `MetricService` (require{Read,Create,Update,Delete} on `METRICS`) and `DashboardService`
  (require* on `DASHBOARDS`, incl. widgets). Metric/dashboard read endpoints now take `@AuthenticationPrincipal`.
  Verified: restricted role → GET metrics 200, POST metrics 403, dashboards 403; granting CREATE → POST 201.
- `UserResponse` now includes `roleIds` and `roleNames` from the user_roles join.

### PostgreSQL-level roles (GUI)

- **Table:** `managed_pg_roles` tracks PostgreSQL roles created through the app.
- `POST /api/roles/pg` runs `CREATE ROLE ... WITH LOGIN PASSWORD`. Input validated (alphanumeric + underscore).
- `DELETE /api/roles/pg/{id}` runs `DROP ROLE`.
- `POST /api/roles/pg/{roleName}/grant` and `.../revoke` run SQL GRANT/REVOKE on specified tables.
- `GET /api/roles/pg/{roleName}/privileges` queries `information_schema.table_privileges`.
- All operations use strict SQL injection prevention via `sanitize()` (regex `^[a-zA-Z][a-zA-Z0-9_]*$`).
  Only managed roles can be granted/revoked/dropped.
- **Lazy-loading trap:** `AppRole.permissions` is LAZY. `AppRoleService.list()` and `get()` force-initialize
  permissions inside `@Transactional(readOnly = true)`. New read-only methods must do the same or risk
  `LazyInitializationException`.

## Column encryption (TZ_Column_Encryption, `com.monitoring.encryption`)

Two independent demo paths, each with its own key and its own table:

- **App-level AES-256-GCM** — table `metric_values_encrypted_app` (`value_ciphertext TEXT`, `iv`).
  `AppEncryptionService` encrypts in Java (`CryptoUtils`, IV packed separately) before insert and decrypts on
  read only when `decrypt=true`. Data keys live in `encryption_keys`, wrapped by the master key
  (`ENCRYPTION_MASTER_KEY`); `EncryptionKeyService.requirePlainKey` unwraps them.
- **DB-level pgcrypto** — table `metric_values_encrypted_pg` (`value_ciphertext TEXT`, base64 of
  `pgp_sym_encrypt`). `PgcryptoEncryptionService` runs encryption/decryption inside SQL and appends
  `-base64`/`decode(...,'base64')`. `ensurePgcrypto()` checks `pg_extension` first and only creates the
  extension when missing; real connection errors surface as 503 instead of being masked.
- **API:** `/api/encryption/status`, `POST|DELETE /keys/{app|pgcrypto}`, `GET /values/{type}?decrypt=`,
  `POST /values/{type}`. The whole prefix is ADMIN-only (URL rule in `SecurityConfig` + `@PreAuthorize`).
- **Security:** key material is never logged or returned; audit records only the type (`ENCRYPTION_KEY_SET`).
  Decrypt-view is audited as `ENCRYPTION_DECRYPT_VIEW`. Changing a key makes old rows undecryptable (no
  re-encryption) — the UI warns and confirms via `ConfirmModal` before saving.
- **At rest** only ciphertext is stored; `SELECT`-based tests should assert that.
