package ru.practice.servicepulse.monitor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ru.practice.servicepulse.domain.App;
import ru.practice.servicepulse.repository.MonitorRepository;

/**
 * Планировщик опроса: по cron-выражению обходит все зарегистрированные
 * приложения и передаёт каждое в модуль опроса. Ошибка обработки одного
 * приложения фиксируется в журнале и не прерывает обход остальных.
 */
@Component
public class CheckScheduler {

    private static final Logger log = LoggerFactory.getLogger(CheckScheduler.class);

    private final MonitorRepository repository;
    private final HealthPoller poller;

    public CheckScheduler(MonitorRepository repository, HealthPoller poller) {
        this.repository = repository;
        this.poller = poller;
    }

    @Scheduled(cron = "${monitor.cron:0 * * * * *}")
    public void pollAll() {
        for (App app : repository.listApps()) {
            try {
                poller.poll(app);
            } catch (Exception e) {
                log.error("Failed to process application id={}: {}",
                        app.id(), e.getMessage(), e);
            }
        }
    }
}
