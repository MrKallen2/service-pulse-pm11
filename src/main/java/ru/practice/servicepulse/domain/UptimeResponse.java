package ru.practice.servicepulse.domain;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Ответ метода GET /api/stats/uptime.
 *
 * @param checks количество проверок по каждому состоянию (UP/DOWN)
 */
public record UptimeResponse(
        long appId,
        String appName,
        Instant from,
        Instant to,
        long totalMs,
        long downtimeMs,
        double uptimePercent,
        Map<String, Long> checks,
        List<DowntimeWindow> downtimes) {
}
