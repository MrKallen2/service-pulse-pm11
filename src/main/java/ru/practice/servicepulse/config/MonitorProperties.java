package ru.practice.servicepulse.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Настройки сервиса мониторинга. Значения читаются из application.yml
 * и могут быть переопределены переменными окружения.
 */
@Component
@ConfigurationProperties(prefix = "monitor")
public class MonitorProperties {

    /** cron-выражение расписания опроса (по умолчанию — начало каждой минуты). */
    private String cron = "0 * * * * *";

    /** Время ожидания ответа наблюдаемого приложения, мс. */
    private long timeoutMs = 3000;

    /** Пароль учётной записи администратора (MONITOR_ADMIN_PASSWORD). */
    private String adminPassword = "";

    /** Пароль учётной записи пользователя API (MONITOR_READER_PASSWORD). */
    private String readerPassword = "";

    public String getCron() {
        return cron;
    }

    public void setCron(String cron) {
        this.cron = cron;
    }

    public long getTimeoutMs() {
        return timeoutMs;
    }

    public void setTimeoutMs(long timeoutMs) {
        this.timeoutMs = timeoutMs;
    }

    public String getAdminPassword() {
        return adminPassword;
    }

    public void setAdminPassword(String adminPassword) {
        this.adminPassword = adminPassword;
    }

    public String getReaderPassword() {
        return readerPassword;
    }

    public void setReaderPassword(String readerPassword) {
        this.readerPassword = readerPassword;
    }
}
