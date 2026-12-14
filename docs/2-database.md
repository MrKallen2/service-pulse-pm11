# 2. Структура базы данных

СУБД — PostgreSQL 16. Полная схема: `src/main/resources/sql/schema.sql`
(применяется автоматически при каждом запуске, повторное применение
безвредно).

## Таблицы

### app_users — учётные записи

| Поле | Тип | Ограничение |
|---|---|---|
| username | VARCHAR(80) | первичный ключ |
| password_hash | VARCHAR(100) | NOT NULL (BCrypt) |
| role | VARCHAR(16) | NOT NULL, CHECK IN ('ADMIN', 'API_USER') |

### apps — наблюдаемые приложения

| Поле | Тип | Ограничение |
|---|---|---|
| id | BIGSERIAL | первичный ключ |
| name | VARCHAR(100) | NOT NULL, UNIQUE |
| health_url | VARCHAR(2048) | NOT NULL, UNIQUE |
| created_at | TIMESTAMPTZ | NOT NULL, DEFAULT now() |
| created_by | VARCHAR(80) | NOT NULL, FK → app_users(username) |

### health_checks — результаты проверок

| Поле | Тип | Ограничение |
|---|---|---|
| id | BIGSERIAL | первичный ключ |
| app_id | BIGINT | NOT NULL, FK → apps(id) ON DELETE CASCADE |
| checked_at | TIMESTAMPTZ | NOT NULL |
| status | VARCHAR(16) | NOT NULL, CHECK IN ('UP', 'DOWN') |
| reason | VARCHAR(32) | NOT NULL |
| http_status | INTEGER | допускает NULL (ответа нет) |
| duration_ms | BIGINT | NOT NULL, CHECK ≥ 0 |

### downtime_periods — периоды недоступности

| Поле | Тип | Ограничение |
|---|---|---|
| id | BIGSERIAL | первичный ключ |
| app_id | BIGINT | NOT NULL, FK → apps(id) ON DELETE CASCADE |
| started_at | TIMESTAMPTZ | NOT NULL |
| ended_at | TIMESTAMPTZ | NULL — период ещё не закрыт |
| reason | VARCHAR(32) | NOT NULL |

## Индексы

- `idx_checks_app_time` — (app_id, checked_at, id): выборка наблюдений за
  период и «последнего наблюдения до начала» одним запросом.
- `idx_downtime_app_start` — (app_id, started_at): список периодов
  недоступности в порядке начала.
- `uq_open_downtime` — уникальный частичный индекс (app_id)
  `WHERE ended_at IS NULL`: на приложение — не более одного незакрытого
  периода (защита от гонок параллельных опросов).

## Связи

```
app_users 1 ──── * apps 1 ──── * health_checks
                        │
                        └──── * downtime_periods
```

Каскадное удаление: удаление приложения убирает его проверки и периоды
простоя. Учётные записи не удаляются каскадно — история проверок сохраняет
ссылку на автора (`created_by`).
