package ru.practice.servicepulse.monitor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import ru.practice.servicepulse.config.MonitorProperties;
import ru.practice.servicepulse.domain.App;
import ru.practice.servicepulse.domain.ProbeResult;
import ru.practice.servicepulse.repository.MonitorRepository;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;

/**
 * Модуль периодического опроса: выполняет GET-запрос на адрес
 * health_url наблюдаемого приложения и сохраняет классифицированный
 * результат в базу данных. Длительность измеряется через
 * System.nanoTime, поэтому перевод системных часов на неё не влияет.
 */
@Component
public class HealthPoller {

    private static final Logger log = LoggerFactory.getLogger(HealthPoller.class);

    private final HttpClient client;
    private final MonitorRepository repository;
    private final long timeoutMs;

    public HealthPoller(MonitorRepository repository, MonitorProperties properties) {
        this.repository = repository;
        this.timeoutMs = properties.getTimeoutMs();
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(timeoutMs))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    public void poll(App app) {
        long start = System.nanoTime();
        HttpRequest request = HttpRequest
                .newBuilder(URI.create(app.healthUrl()))
                .timeout(Duration.ofMillis(timeoutMs))
                .header("Accept", "application/json")
                .GET().build();
        try {
            HttpResponse<String> response = client.send(
                    request, HttpResponse.BodyHandlers.ofString());
            ProbeResult result = ProbeClassifier.classify(
                    response.statusCode(), response.body());
            repository.saveCheck(app.id(), result, elapsed(start));
        } catch (HttpTimeoutException e) {
            log.debug("Timeout polling application id={}", app.id());
            repository.saveCheck(app.id(), ProbeResult.timeout(), elapsed(start));
        } catch (IOException e) {
            log.debug("Connection error polling application id={}: {}",
                    app.id(), e.getMessage());
            repository.saveCheck(app.id(), ProbeResult.unreachable(), elapsed(start));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            repository.saveCheck(app.id(), ProbeResult.unreachable(), elapsed(start));
        }
    }

    private static long elapsed(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }
}
