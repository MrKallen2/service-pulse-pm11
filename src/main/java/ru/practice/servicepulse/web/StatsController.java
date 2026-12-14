package ru.practice.servicepulse.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import ru.practice.servicepulse.domain.DowntimeWindow;
import ru.practice.servicepulse.domain.UptimeResponse;
import ru.practice.servicepulse.stats.StatsService;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Выдача статистики доступности: процент за период, периоды
 * недоступности и текущее состояние приложения. Параметры периода
 * передаются в формате ISO-8601; некорректные значения приводят
 * к ответу с кодом 400.
 */
@RestController
@RequestMapping("/api/stats")
public class StatsController {

    private final StatsService stats;

    public StatsController(StatsService stats) {
        this.stats = stats;
    }

    /** Процент доступности за период (формула (1)). */
    @GetMapping("/uptime")
    public UptimeResponse uptime(@RequestParam long appId,
                                 @RequestParam String from,
                                 @RequestParam String to) {
        Instant[] period = period(from, to);
        return stats.uptime(appId, period[0], period[1]);
    }

    /** Периоды недоступности за период. */
    @GetMapping("/downtimes")
    public List<DowntimeWindow> downtimes(@RequestParam long appId,
                                          @RequestParam String from,
                                          @RequestParam String to) {
        Instant[] period = period(from, to);
        return stats.downtimes(appId, period[0], period[1]);
    }

    /** Текущее состояние в формате Actuator Health. */
    @GetMapping("/status")
    public StatsService.StatusResponse status(@RequestParam long appId) {
        return stats.status(appId);
    }

    private static Instant[] period(String from, String to) {
        Instant start;
        Instant end;
        try {
            start = Instant.parse(from);
            end = Instant.parse(to);
        } catch (DateTimeParseException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Period boundaries must be ISO-8601 instants");
        }
        if (!end.isAfter(start)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "'to' must be later than 'from'");
        }
        return new Instant[]{start, end};
    }
}
