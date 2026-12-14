package ru.practice.servicepulse.domain;

import java.time.Instant;

/**
 * Точка наблюдения для расчёта доступности: момент времени,
 * состояние (true — недоступно) и причина.
 */
public record CheckPoint(Instant at, boolean down, String reason) {
}
