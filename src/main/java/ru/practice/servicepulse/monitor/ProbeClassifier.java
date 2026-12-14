package ru.practice.servicepulse.monitor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ru.practice.servicepulse.domain.ProbeResult;

/**
 * Классификация ответа наблюдаемого приложения по правилам:
 *
 * <ul>
 *   <li>2xx и поле status=UP — состояние UP, причина OK;</li>
 *   <li>поле status=DOWN или OUT_OF_SERVICE — состояние DOWN,
 *       причина REPORTED_DOWN (ответ получен);</li>
 *   <li>код не 2xx и тело не содержит поля status — HTTP_ERROR;</li>
 *   <li>2xx, но тело не является корректным JSON или не содержит
 *       поля status — INVALID_RESPONSE.</li>
 * </ul>
 *
 * Состояния TIMEOUT и CONNECTION_ERROR формируются не здесь:
 * они создаются модулем опроса при отсутствии ответа.
 */
public final class ProbeClassifier {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private ProbeClassifier() {
    }

    public static ProbeResult classify(int statusCode, String body) {
        String reported = statusField(body);
        boolean okCode = statusCode >= 200 && statusCode < 300;

        if ("DOWN".equals(reported) || "OUT_OF_SERVICE".equals(reported)) {
            return new ProbeResult("DOWN", "REPORTED_DOWN", statusCode);
        }
        if (okCode && "UP".equals(reported)) {
            return new ProbeResult("UP", "OK", statusCode);
        }
        if (okCode) {
            return new ProbeResult("DOWN", "INVALID_RESPONSE", statusCode);
        }
        return new ProbeResult("DOWN", "HTTP_ERROR", statusCode);
    }

    /** Возвращает значение текстового поля status либо null, если его нет. */
    private static String statusField(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            JsonNode node = MAPPER.readTree(body);
            if (node == null || !node.isObject()) {
                return null;
            }
            JsonNode status = node.get("status");
            return status != null && status.isTextual() ? status.asText() : null;
        } catch (Exception e) {
            return null;
        }
    }
}
