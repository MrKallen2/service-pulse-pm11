package ru.practice.servicepulse.domain;

import java.time.Instant;

/** Наблюдаемое приложение (строка таблицы apps). */
public record App(long id, String name, String healthUrl, Instant createdAt, String createdBy) {
}
