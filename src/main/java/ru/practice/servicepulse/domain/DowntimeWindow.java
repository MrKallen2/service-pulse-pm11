package ru.practice.servicepulse.domain;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

/**
 * Период недоступности. Для незавершённого периода поле to
 * не включается в ответ (null).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DowntimeWindow(Instant from, Instant to, long durationMs, String reason) {
}
