package ru.practice.servicepulse.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Результат расчёта доступности за период.
 *
 * @param total   общая длительность периода, мс
 * @param down    суммарная длительность недоступности, мс
 * @param percent процент доступности (округление выполняется при выдаче)
 * @param points  последовательность наблюдений, по которым выполнен расчёт
 */
public record Statistics(long total, long down, double percent, List<CheckPoint> points) {

    /**
     * Периоды недоступности, построенные по последовательности наблюдений.
     * Интервалы нулевой длины отбрасываются; незавершённый период
     * закрывается правой границей запроса.
     */
    public List<DowntimeWindow> windows(Instant from, Instant to) {
        List<DowntimeWindow> result = new ArrayList<>();
        Instant openedAt = null;
        String reason = null;

        for (int i = 0; i < points.size(); i++) {
            CheckPoint point = points.get(i);
            if (point.down() && openedAt == null) {
                openedAt = point.at().isBefore(from) ? from : point.at();
                reason = point.reason();
            }
            if (!point.down() && openedAt != null) {
                if (point.at().isAfter(openedAt)) {
                    result.add(new DowntimeWindow(openedAt, point.at(),
                            Duration.between(openedAt, point.at()).toMillis(), reason));
                }
                openedAt = null;
                reason = null;
            }
            if (openedAt != null && i == points.size() - 1 && to.isAfter(openedAt)) {
                result.add(new DowntimeWindow(openedAt, to,
                        Duration.between(openedAt, to).toMillis(), reason));
            }
        }
        return result;
    }
}
