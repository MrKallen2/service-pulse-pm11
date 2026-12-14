# 3. Программный интерфейс

Базовый адрес: `http://localhost:8080`. Аутентификация — HTTP Basic
(заголовок `Authorization: Basic base64(логин:пароль)`).
Все ответы — JSON; ошибки оформляются в формате Problem Details
(RFC 9457): поля `type`, `title`, `status`, `detail`.

## Маршруты

| Метод | Путь | Доступ | Назначение |
|---|---|---|---|
| GET | `/actuator/health` | без аутентификации | контроль работоспособности сервиса |
| POST | `/api/admin/apps` | `ADMIN` | регистрация приложения |
| GET | `/api/admin/apps` | `ADMIN` | список приложений (полный) |
| DELETE | `/api/admin/apps/{id}` | `ADMIN` | удаление приложения |
| GET | `/api/apps` | `ADMIN`, `API_USER` | список приложений (чтение) |
| GET | `/api/stats/uptime` | `ADMIN`, `API_USER` | процент доступности за период |
| GET | `/api/stats/downtimes` | `ADMIN`, `API_USER` | периоды недоступности |
| GET | `/api/stats/status` | `ADMIN`, `API_USER` | текущее состояние приложения |

## Параметры запросов статистики

| Параметр | Тип | Формат |
|---|---|---|
| `appId` | целое | идентификатор приложения |
| `from` | строка | момент времени ISO-8601, например `2026-12-11T10:00:00Z` |
| `to` | строка | момент времени ISO-8601, строго позже `from` |

## Примеры

### Регистрация приложения

```http
POST /api/admin/apps
Authorization: Basic YWRtaW46...
Content-Type: application/json

{"name": "demo-service", "healthUrl": "http://localhost:9090/actuator/health"}
```

Ответ `201 Created`:

```json
{
  "id": 1,
  "name": "demo-service",
  "healthUrl": "http://localhost:9090/actuator/health",
  "createdAt": "2026-12-11T10:05:12.483Z"
}
```

### Процент доступности

```http
GET /api/stats/uptime?appId=1&from=2026-12-11T10:00:00Z&to=2026-12-11T11:00:00Z
```

Ответ `200 OK`:

```json
{
  "appId": 1,
  "appName": "demo-service",
  "from": "2026-12-11T10:00:00Z",
  "to": "2026-12-11T11:00:00Z",
  "totalMs": 3600000,
  "downtimeMs": 412000,
  "uptimePercent": 88.56,
  "checks": {"DOWN": 1, "UP": 2},
  "downtimes": [
    {"from": "2026-12-11T10:51:00Z", "to": "2026-12-11T10:57:52Z",
     "durationMs": 412000, "reason": "REPORTED_DOWN"}
  ]
}
```

### Текущее состояние (формат Actuator Health)

```http
GET /api/stats/status?appId=1
```

```json
{
  "status": "UP",
  "details": {
    "appId": 1,
    "name": "demo-service",
    "checkedAt": "2026-12-11T11:00:03Z",
    "status": "UP",
    "reason": "OK",
    "httpStatus": 200,
    "durationMs": 15
  }
}
```

## Коды ответов

| Код | Условие |
|---|---|
| 200 | успешное чтение |
| 201 | приложение зарегистрировано |
| 204 | приложение удалено |
| 400 | некорректные поля (валидация), неверный формат или порядок периодов |
| 401 | нет учётных данных или неверный пароль |
| 403 | роль не даёт права на операцию |
| 404 | приложение не найдено |
| 409 | дубликат имени или адреса проверки |
| 422 | за период нет ни одного наблюдения (состояние не выдумывается) |
| 500 | непредвиденная ошибка (без раскрытия внутренних сведений) |

## Классификация ответов наблюдаемого приложения

| Ответ наблюдаемого приложения | Состояние | Причина |
|---|---|---|
| 2xx и `{"status":"UP"}` | UP | `OK` |
| `{"status":"DOWN"}` или `OUT_OF_SERVICE` (любой код) | DOWN | `REPORTED_DOWN` |
| код не 2xx, тело без поля `status` | DOWN | `HTTP_ERROR` |
| 2xx, тело не JSON или нет текстового поля `status` | DOWN | `INVALID_RESPONSE` |
| нет ответа за отведённое время | DOWN | `TIMEOUT` |
| соединение не установлено | DOWN | `CONNECTION_ERROR` |
