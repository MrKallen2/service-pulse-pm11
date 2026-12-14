package ru.practice.servicepulse.stats;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import ru.practice.servicepulse.domain.App;
import ru.practice.servicepulse.domain.CheckPoint;
import ru.practice.servicepulse.domain.DowntimeWindow;
import ru.practice.servicepulse.domain.Statistics;
import ru.practice.servicepulse.domain.UptimeResponse;
import ru.practice.servicepulse.repository.MonitorRepository;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Сервис статистики: процент доступности, периоды простоя, текущее состояние. */
@Service
public class StatsService {

    private final MonitorRepository repository;
    private final UptimeCalculator calculator;

    public StatsService(MonitorRepository repository, UptimeCalculator calculator) {
        this.repository = repository;
        this.calculator = calculator;
    }

    public UptimeResponse uptime(long appId, Instant from, Instant to) {
        App app = requireApp(appId);
        Statistics stats = calculator.calculate(appId, from, to);

        Map<String, Long> counts = new TreeMap<>();
        for (CheckPoint point : stats.points()) {
            counts.merge(point.down() ? "DOWN" : "UP", 1L, Long::sum);
        }
        double percent = Math.round(stats.percent() * 100.0) / 100.0;
        List<DowntimeWindow> windows = stats.windows(from, to);

        return new UptimeResponse(appId, app.name(), from, to,
                stats.total(), stats.down(), percent, counts, windows);
    }

    public List<DowntimeWindow> downtimes(long appId, Instant from, Instant to) {
        requireApp(appId);
        return repository.listDowntimes(appId, from, to);
    }

    /** Ответ в формате Actuator Health: {"status":"UP|DOWN","details":{...}}. */
    public StatusResponse status(long appId) {
        App app = requireApp(appId);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("appId", app.id());
        details.put("name", app.name());

        var last = repository.lastCheck(appId);
        if (last.isEmpty()) {
            details.put("reason", "NO_CHECKS");
            return new StatusResponse("DOWN", details);
        }
        var check = last.get();
        details.put("checkedAt", check.checkedAt());
        details.put("status", check.status());
        details.put("reason", check.reason());
        details.put("httpStatus", check.httpStatus());
        details.put("durationMs", check.durationMs());
        return new StatusResponse("UP".equals(check.status()) ? "UP" : "DOWN", details);
    }

    private App requireApp(long appId) {
        return repository.findApp(appId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Application " + appId + " is not registered"));
    }

    /** Текущее состояние приложения в формате Actuator Health. */
    public record StatusResponse(String status, Map<String, Object> details) {
    }
}
