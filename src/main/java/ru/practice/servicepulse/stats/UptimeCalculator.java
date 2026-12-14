package ru.practice.servicepulse.stats;

import org.springframework.stereotype.Component;
import ru.practice.servicepulse.domain.CheckPoint;
import ru.practice.servicepulse.domain.NoObservationsException;
import ru.practice.servicepulse.domain.Statistics;
import ru.practice.servicepulse.repository.MonitorRepository;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Расчёт процента доступности за период по последовательности наблюдений.
 * Класс не зависит от фреймворка и проверяется модульными тестами.
 */
@Component
public class UptimeCalculator {

    private final MonitorRepository repository;

    public UptimeCalculator(MonitorRepository repository) {
        this.repository = repository;
    }

    /**
     * Формула (1): A = (Tобщ − Tнед) / Tобщ × 100 %.
     * Состояние на левой границе переносится к началу периода;
     * период без исходного наблюдения отклоняется (код 422).
     */
    public Statistics calculate(long appId, Instant from, Instant to) {
        List<CheckPoint> points = repository.range(appId, from, to);
        if (points.isEmpty()) {
            throw new NoObservationsException(appId, from);
        }
        long total = Duration.between(from, to).toMillis();
        long down = 0;
        boolean open = false;
        Instant openedAt = null;

        for (int i = 0; i < points.size(); i++) {
            CheckPoint point = points.get(i);
            if (point.down() && !open) {
                openedAt = point.at().isBefore(from) ? from : point.at();
                open = true;
            }
            if (!point.down() && open) {
                down += Duration.between(openedAt, point.at()).toMillis();
                open = false;
            }
            if (open && i == points.size() - 1) {
                down += Duration.between(openedAt, to).toMillis();
            }
        }
        double percent = (total - down) * 100.0 / total;
        return new Statistics(total, down, percent, points);
    }
}
