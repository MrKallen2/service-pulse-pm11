package ru.practice.servicepulse.monitor;

import org.junit.jupiter.api.Test;
import ru.practice.servicepulse.domain.ProbeResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Тесты классификатора ответов наблюдаемых приложений (14 проверок).
 */
class ProbeClassifierTest {

    // ------------------------------------------------------------- состояние UP

    @Test
    void upStatusWithOkCode() {
        ProbeResult r = ProbeClassifier.classify(200, "{\"status\":\"UP\"}");
        assertEquals("UP", r.status());
        assertEquals("OK", r.reason());
        assertEquals(200, r.httpStatus());
    }

    // ------------------------------------------------- состояние DOWN (ответ получен)

    @Test
    void downStatusWithCode200() {
        ProbeResult r = ProbeClassifier.classify(200, "{\"status\":\"DOWN\"}");
        assertEquals("DOWN", r.status());
        assertEquals("REPORTED_DOWN", r.reason());
        assertEquals(200, r.httpStatus());
    }

    @Test
    void downStatusWithCode503() {
        ProbeResult r = ProbeClassifier.classify(503, "{\"status\":\"DOWN\"}");
        assertEquals("DOWN", r.status());
        assertEquals("REPORTED_DOWN", r.reason());
        assertEquals(503, r.httpStatus());
    }

    @Test
    void outOfServiceStatusIsReportedDown() {
        ProbeResult r = ProbeClassifier.classify(200, "{\"status\":\"OUT_OF_SERVICE\"}");
        assertEquals("DOWN", r.status());
        assertEquals("REPORTED_DOWN", r.reason());
    }

    @Test
    void downStatusWinsOverServerErrorCode() {
        ProbeResult r = ProbeClassifier.classify(500, "{\"status\":\"DOWN\"}");
        assertEquals("DOWN", r.status());
        assertEquals("REPORTED_DOWN", r.reason());
        assertEquals(500, r.httpStatus());
    }

    // ------------------------------------------------------------- HTTP_ERROR

    @Test
    void serverErrorWithoutStatusField() {
        ProbeResult r = ProbeClassifier.classify(500, "");
        assertEquals("DOWN", r.status());
        assertEquals("HTTP_ERROR", r.reason());
        assertEquals(500, r.httpStatus());
    }

    @Test
    void notFoundWithPlainTextBody() {
        ProbeResult r = ProbeClassifier.classify(404, "Page not found");
        assertEquals("DOWN", r.status());
        assertEquals("HTTP_ERROR", r.reason());
        assertEquals(404, r.httpStatus());
    }

    // ------------------------------------------------------ INVALID_RESPONSE

    @Test
    void okCodeWithInvalidJson() {
        ProbeResult r = ProbeClassifier.classify(200, "<html>oops</html>");
        assertEquals("DOWN", r.status());
        assertEquals("INVALID_RESPONSE", r.reason());
        assertEquals(200, r.httpStatus());
    }

    @Test
    void okCodeWithMissingStatusField() {
        ProbeResult r = ProbeClassifier.classify(200, "{\"details\":\"db\"}");
        assertEquals("DOWN", r.status());
        assertEquals("INVALID_RESPONSE", r.reason());
    }

    @Test
    void okCodeWithEmptyBody() {
        ProbeResult r = ProbeClassifier.classify(204, "");
        assertEquals("DOWN", r.status());
        assertEquals("INVALID_RESPONSE", r.reason());
        assertEquals(204, r.httpStatus());
    }

    @Test
    void okCodeWithNullBody() {
        ProbeResult r = ProbeClassifier.classify(200, null);
        assertEquals("DOWN", r.status());
        assertEquals("INVALID_RESPONSE", r.reason());
    }

    @Test
    void okCodeWithNonTextualStatus() {
        ProbeResult r = ProbeClassifier.classify(200, "{\"status\":5}");
        assertEquals("DOWN", r.status());
        assertEquals("INVALID_RESPONSE", r.reason());
    }

    // ------------------------------------- состояния без ответа (опрос)

    @Test
    void timeoutFactory() {
        ProbeResult r = ProbeResult.timeout();
        assertEquals("DOWN", r.status());
        assertEquals("TIMEOUT", r.reason());
        assertNull(r.httpStatus());
    }

    @Test
    void unreachableFactory() {
        ProbeResult r = ProbeResult.unreachable();
        assertEquals("DOWN", r.status());
        assertEquals("CONNECTION_ERROR", r.reason());
        assertNull(r.httpStatus());
    }
}
