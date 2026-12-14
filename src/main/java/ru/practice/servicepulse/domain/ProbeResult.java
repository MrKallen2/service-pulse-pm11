package ru.practice.servicepulse.domain;

/**
 * Результат одного опроса наблюдаемого приложения.
 *
 * @param status     UP или DOWN (значения поля status таблицы health_checks)
 * @param reason     класс причины: OK, REPORTED_DOWN, HTTP_ERROR,
 *                   INVALID_RESPONSE, TIMEOUT, CONNECTION_ERROR
 * @param httpStatus код HTTP-ответа либо null, если ответа не получено
 */
public record ProbeResult(String status, String reason, Integer httpStatus) {

    public static ProbeResult timeout() {
        return new ProbeResult("DOWN", "TIMEOUT", null);
    }

    public static ProbeResult unreachable() {
        return new ProbeResult("DOWN", "CONNECTION_ERROR", null);
    }
}
