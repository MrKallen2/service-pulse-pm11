# 4. Развёртывание

## Состав развёртывания

- Приложение — Java-архив `service-pulse-1.0.0.jar` (Spring Boot, самодостаточный).
- СУБД — PostgreSQL 16 в контейнере Docker (описание — `docker-compose.yml`).

## Локальное развёртывание

```bash
# 1. База данных
docker compose up -d

# 2. Переменные окружения (PowerShell)
$env:MONITOR_ADMIN_PASSWORD = "admin-secret-1"
$env:MONITOR_READER_PASSWORD = "reader-secret-2"
# при необходимости — параметры подключения:
# $env:DB_URL = "jdbc:postgresql://localhost:5432/servicepulse"
# $env:DB_USER = "servicepulse"
# $env:DB_PASSWORD = "servicepulse"

# 3. Сборка и запуск
./mvnw clean package
java -jar target/service-pulse-1.0.0.jar
```

Приложение слушает порт 8080. Проверка: `curl http://localhost:8080/actuator/health`
→ `{"status":"UP"}`.

## Переменные окружения

| Переменная | Назначение | По умолчанию |
|---|---|---|
| `DB_URL` | JDBC-адрес СБД | `jdbc:postgresql://localhost:5432/servicepulse` |
| `DB_USER` | Пользователь СБД | `servicepulse` |
| `DB_PASSWORD` | Пароль пользователя СБД | `servicepulse` |
| `MONITOR_CRON` | Расписание опроса (cron) | `0 * * * * *` |
| `MONITOR_TIMEOUT_MS` | Таймаут опроса, мс | `3000` |
| `MONITOR_ADMIN_PASSWORD` | Пароль администратора (обязателен при первом запуске) | — |
| `MONITOR_READER_PASSWORD` | Пароль пользователя API (обязателен при первом запуске) | — |

Требования к паролям: не короче 8 символов, пароль администратора и
пользователя API должны различаться. Нарушение приводит к остановке
запуска с пояснением в журнале.

## Первый запуск

1. Схема базы данных применяется автоматически из `sql/schema.sql`.
2. Создаются учётные записи `admin` (роль `ADMIN`) и `reader` (роль
   `API_USER`); при повторных запусках существующие записи не
   перезаписываются.
3. По расписанию `MONITOR_CRON` начинается опрос приложений
   (по умолчанию — начало каждой минуты).

## Остановка

```bash
# приложение: Ctrl+C или
Get-Process -Name java | Stop-Process   # осторожно: останавливает все Java-процессы

# база данных
docker compose down
# с сохранением данных: docker compose stop
```

## Примечания

- Схема применяется при каждом запуске; повторное выполнение операторов
  CREATE безопасно (ошибки «уже существует» не прерывают запуск).
- Для промышленного развёртывания пароли следует задавать через
  защищённое хранилище секретов, а не через переменные окружения
  процесса.
