package ru.practice.servicepulse.domain;

import java.time.Instant;

/**
 * Ошибка предметной области: к началу запрошенного периода
 * нет ни одного наблюдения. Обрабатывается как код 422 —
 * система не выдумывает состояние за время без наблюдений.
 */
public class NoObservationsException extends RuntimeException {

    private final long appId;
    private final Instant from;

    public NoObservationsException(long appId, Instant from) {
        super("No health observations for application " + appId
                + " at or before " + from);
        this.appId = appId;
        this.from = from;
    }

    public long getAppId() {
        return appId;
    }

    public Instant getFrom() {
        return from;
    }
}
