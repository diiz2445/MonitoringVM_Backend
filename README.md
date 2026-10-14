# Monitoring Backend MVP

Система мониторинга загрузки сервера (аналог упрощённого Grafana + Prometheus).

**Стек:** Java 21 · Spring Boot 3.3 · PostgreSQL · JWT · Flyway

## Быстрый старт в IntelliJ IDEA

### 1. Открыть проект

```
File → Open → выбрать папку monitoring-backend
```

IDEA автоматически распознает Maven-проект (`pom.xml`).

### 2. Запустить PostgreSQL

```bash
docker compose up -d
```

Или создать БД вручную:
```sql
CREATE USER monitoring WITH PASSWORD 'monitoring';
CREATE DATABASE monitoring OWNER monitoring;
```

### 3. Запуск приложения

В IDEA:
1. Открыть `MonitoringApplication.java`
2. Нажать ▶ Run (или `Shift+F10`)
3. Дождаться: `Started MonitoringApplication`

Альтернатива (терминал):
```bash
./mvnw spring-boot:run
```

### 4. Проверка

| URL | Описание |
|-----|----------|
| http://localhost:8080/swagger-ui.html | Swagger UI |
| http://localhost:8080/actuator/health | Health check |
| POST http://localhost:8080/api/auth/login | Вход |

**Логин по умолчанию:** `admin` / `admin123`

### Пример login

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"login":"admin","password":"admin123"}'
```

## Профиль `dev` (H2 in-memory, без PostgreSQL)

В Run Configuration → Active profiles → `dev`

или:
```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

> В режиме `dev` некоторые PostgreSQL-специфичные типы (INET, BIGINT[]) могут работать ограниченно. Для полного функционала используйте PostgreSQL.

## Структура пакетов

```
com.monitoring
├── auth          — JWT login/refresh/logout
├── user          — CRUD пользователей (ADMIN)
├── metric
│   ├── definition — CRUD метрик + test-run
│   ├── collector  — ScriptExecutor + scheduled collector
│   └── storage    — historical values + retention
├── dashboard     — дашборды и виджеты
├── audit         — журнал действий
├── security      — JWT filter, UserPrincipal
├── config        — SecurityConfig, DataInitializer
└── job           — RetentionCleanupJob
```

## Конфигурация

`src/main/resources/application.yml`:

| Параметр | По умолчанию | Описание |
|----------|--------------|----------|
| `monitoring.jwt.access-ttl-min` | 20 | TTL access-токена (мин) |
| `monitoring.jwt.refresh-ttl-days` | 14 | TTL refresh-токена (дни) |
| `monitoring.collector.interval-ms` | 30000 | Интервал сбора метрик |
| `monitoring.collector.script-timeout-sec` | 8 | Таймаут bash-скрипта |
| `monitoring.retention.days` | 30 | Срок хранения сырых данных |

## Требования

- JDK 21+
- Maven 3.9+ (или встроенный wrapper)
- Docker (для PostgreSQL) или локальный PostgreSQL 14+
