CREATE TABLE app_users (
    username      VARCHAR(80) PRIMARY KEY,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(16) NOT NULL
                  CHECK (role IN ('ADMIN', 'API_USER'))
);

CREATE TABLE apps (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL UNIQUE,
    health_url  VARCHAR(2048) NOT NULL UNIQUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_by  VARCHAR(80) NOT NULL
                REFERENCES app_users (username)
);

CREATE TABLE health_checks (
    id          BIGSERIAL PRIMARY KEY,
    app_id      BIGINT NOT NULL
                REFERENCES apps (id) ON DELETE CASCADE,
    checked_at  TIMESTAMPTZ NOT NULL,
    status      VARCHAR(16) NOT NULL
                CHECK (status IN ('UP', 'DOWN')),
    reason      VARCHAR(32) NOT NULL,
    http_status INTEGER,
    duration_ms BIGINT NOT NULL CHECK (duration_ms >= 0)
);

CREATE TABLE downtime_periods (
    id         BIGSERIAL PRIMARY KEY,
    app_id     BIGINT NOT NULL
               REFERENCES apps (id) ON DELETE CASCADE,
    started_at TIMESTAMPTZ NOT NULL,
    ended_at   TIMESTAMPTZ,
    reason     VARCHAR(32) NOT NULL
);

CREATE INDEX idx_checks_app_time
    ON health_checks (app_id, checked_at, id);
CREATE INDEX idx_downtime_app_start
    ON downtime_periods (app_id, started_at);
CREATE UNIQUE INDEX uq_open_downtime
    ON downtime_periods (app_id) WHERE ended_at IS NULL;
