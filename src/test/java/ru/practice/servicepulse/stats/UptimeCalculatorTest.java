package ru.practice.servicepulse.stats;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.practice.servicepulse.domain.CheckPoint;
import ru.practice.servicepulse.domain.NoObservationsException;
import ru.practice.servicepulse.domain.Statistics;
import ru.practice.servicepulse.repository.MonitorRepository;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Модульные тесты расчёта процента доступности (11 проверок):
 * границы временного окна, состояние на левой границе, незавершённый
 * период и отсутствие наблюдений.
 */
class UptimeCalculatorTest {

    private static final Instant FROM = Instant.parse("2026-12-11T10:00:00Z");
    private static final Instant TO = Instant.parse("2026-12-11T11:00:00Z");
    private static final long APP = 3L;
    private static final long HOUR_MS = 3_600_000L;

    private MonitorRepository repository;
    private UptimeCalculator calculator;

    @BeforeEach
    void setUp() {
        repository = mock(MonitorRepository.class);
        calculator = new UptimeCalculator(repository);
    }

    private Statistics calculate(CheckPoint... points) {
        when(repository.range(APP, FROM, TO)).thenReturn(List.of(points));
        return calculator.calculate(APP, FROM, TO);
    }

    @Test
    void throwsWhenNoObservations() {
        when(repository.range(APP, FROM, TO)).thenReturn(List.of());
        assertThrows(NoObservationsException.class,
                () -> calculator.calculate(APP, FROM, TO));
    }

    @Test
    void allChecksUpGivesHundredPercent() {
        Statistics stats = calculate(
                new CheckPoint(FROM.minusSeconds(60), false, "OK"),
                new CheckPoint(FROM.plusSeconds(600), false, "OK"));
        assertEquals(HOUR_MS, stats.total());
        assertEquals(0, stats.down());
        assertEquals(100.0, stats.percent(), 1e-9);
    }

    @Test
    void fullyDownPeriodGivesZeroPercent() {
        Statistics stats = calculate(
                new CheckPoint(FROM.minusSeconds(60), true, "TIMEOUT"));
        assertEquals(HOUR_MS, stats.total());
        assertEquals(HOUR_MS, stats.down());
        assertEquals(0.0, stats.percent(), 1e-9);
    }

    @Test
    void boundaryStateTransferredToWindowStart() {
        // наблюдение до начала периода — DOWN, восстановление через 5 минут
        Statistics stats = calculate(
                new CheckPoint(FROM.minusSeconds(600), true, "REPORTED_DOWN"),
                new CheckPoint(FROM.plusSeconds(300), false, "OK"));
        assertEquals(300_000L, stats.down());
    }

    @Test
    void downtimeStartsAtFirstDownObservation() {
        Statistics stats = calculate(
                new CheckPoint(FROM, false, "OK"),
                new CheckPoint(FROM.plusSeconds(600), true, "HTTP_ERROR"),
                new CheckPoint(FROM.plusSeconds(1200), false, "OK"));
        assertEquals(600_000L, stats.down());
    }

    @Test
    void openDowntimeClosesAtTo() {
        Statistics stats = calculate(
                new CheckPoint(FROM, false, "OK"),
                new CheckPoint(FROM.plusSeconds(600), true, "TIMEOUT"));
        assertEquals(3_000_000L, stats.down());
    }

    @Test
    void multipleDowntimeWindowsSummed() {
        Statistics stats = calculate(
                new CheckPoint(FROM, false, "OK"),
                new CheckPoint(FROM.plusSeconds(600), true, "TIMEOUT"),
                new CheckPoint(FROM.plusSeconds(900), false, "OK"),
                new CheckPoint(FROM.plusSeconds(1800), true, "REPORTED_DOWN"));
        // 300 с + (3600 − 1800) с = 2100 с
        assertEquals(2_100_000L, stats.down());
    }

    @Test
    void zeroLengthWindowDropped() {
        Statistics stats = calculate(
                new CheckPoint(FROM, false, "OK"),
                new CheckPoint(FROM.plusSeconds(600), true, "TIMEOUT"),
                new CheckPoint(FROM.plusSeconds(600), false, "OK"));
        assertEquals(0, stats.down());
        assertTrue(stats.windows(FROM, TO).isEmpty());
    }

    @Test
    void percentComputedByFormula() {
        // пример из отчёта: 3600000 мс, простой 412000 мс → 88,56 %
        Statistics stats = calculate(
                new CheckPoint(FROM.minusSeconds(60), false, "OK"),
                new CheckPoint(FROM.plusSeconds(3060), true, "REPORTED_DOWN"),
                new CheckPoint(FROM.plusSeconds(3472), false, "OK"));
        assertEquals(412_000L, stats.down());
        assertEquals(88.5555, stats.percent(), 0.001);
    }

    @Test
    void windowReasonTakenFromFirstFailure() {
        Statistics stats = calculate(
                new CheckPoint(FROM, false, "OK"),
                new CheckPoint(FROM.plusSeconds(600), true, "TIMEOUT"),
                new CheckPoint(FROM.plusSeconds(900), true, "CONNECTION_ERROR"),
                new CheckPoint(FROM.plusSeconds(1200), false, "OK"));
        var windows = stats.windows(FROM, TO);
        assertEquals(1, windows.size());
        assertEquals("TIMEOUT", windows.get(0).reason());
        assertEquals(600_000L, windows.get(0).durationMs());
    }

    @Test
    void downtimeClosesAtRecoveryObservation() {
        Statistics stats = calculate(
                new CheckPoint(FROM, false, "OK"),
                new CheckPoint(FROM.plusSeconds(600), true, "HTTP_ERROR"),
                new CheckPoint(TO, false, "OK"));
        assertEquals(3_000_000L, stats.down());
        var windows = stats.windows(FROM, TO);
        assertEquals(1, windows.size());
        assertEquals(TO, windows.get(0).to());
    }
}
