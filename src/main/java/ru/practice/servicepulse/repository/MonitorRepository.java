package ru.practice.servicepulse.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ru.practice.servicepulse.domain.App;
import ru.practice.servicepulse.domain.CheckPoint;
import ru.practice.servicepulse.domain.DowntimeWindow;
import ru.practice.servicepulse.domain.ProbeResult;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Доступ к данным мониторинга. Все SQL-запросы сосредоточены здесь,
 * значения передаются отдельно от текста запроса (параметризованные
 * выражения), что исключает подстановку пользовательских данных в SQL.
 */
@Repository
public class MonitorRepository {

    private final JdbcTemplate jdbc;

    public MonitorRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ---------------------------------------------------------------- apps

    public List<App> listApps() {
        return jdbc.query(
                "SELECT id, name, health_url, created_at, created_by FROM apps ORDER BY id",
                (rs, rowNum) -> mapApp(rs));
    }

    public Optional<App> findApp(long id) {
        List<App> found = jdbc.query(
                "SELECT id, name, health_url, created_at, created_by FROM apps WHERE id = ?",
                (rs, rowNum) -> mapApp(rs), id);
        return found.stream().findFirst();
    }

    public App insertApp(String name, String healthUrl, String createdBy) {
        jdbc.update("INSERT INTO apps (name, health_url, created_by) VALUES (?, ?, ?)",
                name, healthUrl, createdBy);
        return jdbc.query(
                "SELECT id, name, health_url, created_at, created_by FROM apps WHERE name = ?",
                (rs, rowNum) -> mapApp(rs), name).get(0);
    }

    public boolean deleteApp(long id) {
        return jdbc.update("DELETE FROM apps WHERE id = ?", id) > 0;
    }

    // -------------------------------------------------------- health_checks

    /**
     * Сохраняет результат проверки и поддерживает периоды недоступности:
     * состояние, отличное от UP, открывает период (если открытого ещё нет),
     * первая успешная проверка после отказа — закрывает его.
     */
    public void saveCheck(long appId, ProbeResult result, long durationMs) {
        Instant checkedAt = Instant.now();
        jdbc.update(
                "INSERT INTO health_checks (app_id, checked_at, status, reason, http_status, duration_ms) "
                        + "VALUES (?, ?, ?, ?, ?, ?)",
                appId, Timestamp.from(checkedAt), result.status(), result.reason(),
                result.httpStatus(), durationMs);

        if ("UP".equals(result.status())) {
            jdbc.update(
                    "UPDATE downtime_periods SET ended_at = ? "
                            + "WHERE app_id = ? AND ended_at IS NULL",
                    Timestamp.from(checkedAt), appId);
        } else {
            Integer open = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM downtime_periods WHERE app_id = ? AND ended_at IS NULL",
                    Integer.class, appId);
            if (open == null || open == 0) {
                jdbc.update(
                        "INSERT INTO downtime_periods (app_id, started_at, reason) VALUES (?, ?, ?)",
                        appId, Timestamp.from(checkedAt), result.reason());
            }
        }
    }

    /**
     * Последнее наблюдение не позже начала периода и все записи строго
     * внутри окна, упорядоченные по времени и идентификатору. Такой подход
     * позволяет определить исходное состояние периода без загрузки всей
     * истории наблюдений.
     */
    public List<CheckPoint> range(long appId, Instant from, Instant to) {
        List<CheckPoint> points = new ArrayList<>();
        jdbc.query(
                "SELECT checked_at, status, reason FROM health_checks "
                        + "WHERE app_id = ? AND checked_at <= ? "
                        + "ORDER BY checked_at DESC, id DESC LIMIT 1",
                (rs, rowNum) -> mapPoint(rs), appId, Timestamp.from(from)).forEach(points::add);
        jdbc.query(
                "SELECT checked_at, status, reason FROM health_checks "
                        + "WHERE app_id = ? AND checked_at > ? AND checked_at <= ? "
                        + "ORDER BY checked_at, id",
                (rs, rowNum) -> mapPoint(rs),
                appId, Timestamp.from(from), Timestamp.from(to)).forEach(points::add);
        return points;
    }

    // ---------------------------------------------------- downtime_periods

    public List<DowntimeWindow> listDowntimes(long appId, Instant from, Instant to) {
        return jdbc.query(
                "SELECT started_at, ended_at, reason FROM downtime_periods "
                        + "WHERE app_id = ? AND started_at < ? "
                        + "AND (ended_at IS NULL OR ended_at > ?) "
                        + "ORDER BY started_at",
                (rs, rowNum) -> {
                    Instant started = toInstant(rs.getTimestamp("started_at"));
                    Instant ended = toInstant(rs.getTimestamp("ended_at"));
                    Instant bound = ended != null ? ended : to;
                    long duration = Duration.between(started,
                            bound.isBefore(started) ? started : bound).toMillis();
                    return new DowntimeWindow(started, ended, duration, rs.getString("reason"));
                }, appId, Timestamp.from(to), Timestamp.from(from));
    }

    // ------------------------------------------------------------ last check

    /** Результат последней проверки приложения для метода status. */
    public record CheckInfo(Instant checkedAt, String status, String reason,
                            Integer httpStatus, long durationMs) {
    }

    public Optional<CheckInfo> lastCheck(long appId) {
        List<CheckInfo> found = jdbc.query(
                "SELECT checked_at, status, reason, http_status, duration_ms "
                        + "FROM health_checks WHERE app_id = ? "
                        + "ORDER BY checked_at DESC, id DESC LIMIT 1",
                (rs, rowNum) -> new CheckInfo(
                        toInstant(rs.getTimestamp("checked_at")),
                        rs.getString("status"),
                        rs.getString("reason"),
                        (Integer) rs.getObject("http_status"),
                        rs.getLong("duration_ms")),
                appId);
        return found.stream().findFirst();
    }

    // --------------------------------------------------------------- mappers

    private static App mapApp(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new App(rs.getLong("id"), rs.getString("name"), rs.getString("health_url"),
                toInstant(rs.getTimestamp("created_at")), rs.getString("created_by"));
    }

    private static CheckPoint mapPoint(java.sql.ResultSet rs)
            throws java.sql.SQLException {
        return new CheckPoint(toInstant(rs.getTimestamp("checked_at")),
                !"UP".equals(rs.getString("status")), rs.getString("reason"));
    }

    private static Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}
