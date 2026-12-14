package ru.practice.servicepulse.domain;

/** Учётная запись пользователя программного интерфейса (таблица app_users). */
public record AppUser(String username, String passwordHash, String role) {
}
