package ru.practice.servicepulse.web;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import ru.practice.servicepulse.config.MonitorProperties;
import ru.practice.servicepulse.domain.App;
import ru.practice.servicepulse.domain.AppUser;
import ru.practice.servicepulse.domain.CheckPoint;
import ru.practice.servicepulse.domain.DowntimeWindow;
import ru.practice.servicepulse.repository.MonitorRepository;
import ru.practice.servicepulse.repository.UserRepository;
import ru.practice.servicepulse.security.MonitorUserDetailsService;
import ru.practice.servicepulse.security.SecurityConfig;
import ru.practice.servicepulse.stats.StatsService;
import ru.practice.servicepulse.stats.UptimeCalculator;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Интеграционные тесты (21 проверка) в контексте Spring с применением
 * MockMvc: авторизация, коды ответов, валидация полей и формат JSON.
 */
@WebMvcTest(controllers = {AppController.class, StatsController.class})
@Import({SecurityConfig.class, MonitorUserDetailsService.class,
        StatsService.class, UptimeCalculator.class})
class ApiIntegrationTest {

    private static final String PASSWORD = "secret123";
    private static final String HASH = new BCryptPasswordEncoder().encode(PASSWORD);
    private static final String APP_JSON =
            "{\"name\":\"demo-service\","
                    + "\"healthUrl\":\"http://localhost:9090/actuator/health\"}";

    private static final Instant FROM = Instant.parse("2026-12-11T10:00:00Z");
    private static final Instant TO = Instant.parse("2026-12-11T11:00:00Z");
    private static final App APP = new App(3L, "demo-service",
            "http://localhost:9090/actuator/health",
            Instant.parse("2026-12-11T09:58:12Z"), "admin");

    @Autowired
    private MockMvc mvc;

    @MockBean
    private MonitorRepository repository;

    @MockBean
    private UserRepository users;

    @BeforeEach
    void setUp() {
        lenient().when(users.findByUsername("admin"))
                .thenReturn(Optional.of(new AppUser("admin", HASH, "ADMIN")));
        lenient().when(users.findByUsername("reader"))
                .thenReturn(Optional.of(new AppUser("reader", HASH, "API_USER")));
    }

    // ---------------------------------------------------------- авторизация

    @Test
    void appsListWithoutAuthenticationGives401() throws Exception {
        mvc.perform(get("/api/apps")).andExpect(status().isUnauthorized());
    }

    @Test
    void adminListWithoutAuthenticationGives401() throws Exception {
        mvc.perform(get("/api/admin/apps")).andExpect(status().isUnauthorized());
    }

    @Test
    void adminListAsReaderGives403() throws Exception {
        mvc.perform(get("/api/admin/apps")
                        .with(SecurityMockMvcRequestPostProcessors.httpBasic("reader", PASSWORD)))
                .andExpect(status().isForbidden());
    }

    @Test
    void createAsReaderGives403() throws Exception {
        mvc.perform(post("/api/admin/apps").contentType(MediaType.APPLICATION_JSON)
                        .content(APP_JSON)
                        .with(SecurityMockMvcRequestPostProcessors.httpBasic("reader", PASSWORD)))
                .andExpect(status().isForbidden());
    }

    @Test
    void deleteAsReaderGives403() throws Exception {
        mvc.perform(delete("/api/admin/apps/3")
                        .with(SecurityMockMvcRequestPostProcessors.httpBasic("reader", PASSWORD)))
                .andExpect(status().isForbidden());
    }

    @Test
    void wrongPasswordGives401() throws Exception {
        mvc.perform(get("/api/apps")
                        .with(SecurityMockMvcRequestPostProcessors.httpBasic("admin", "wrong")))
                .andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------------ операции с приложениями

    @Test
    void appsListAsReaderGives200() throws Exception {
        when(repository.listApps()).thenReturn(List.of(APP));
        mvc.perform(get("/api/apps")
                        .with(SecurityMockMvcRequestPostProcessors.httpBasic("reader", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(3))
                .andExpect(jsonPath("$[0].name").value("demo-service"));
    }

    @Test
    void createValidApplicationGives201() throws Exception {
        when(repository.insertApp("demo-service",
                "http://localhost:9090/actuator/health", "admin")).thenReturn(APP);
        mvc.perform(post("/api/admin/apps").contentType(MediaType.APPLICATION_JSON)
                        .content(APP_JSON)
                        .with(SecurityMockMvcRequestPostProcessors.httpBasic("admin", PASSWORD)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.name").value("demo-service"))
                .andExpect(jsonPath("$.healthUrl")
                        .value("http://localhost:9090/actuator/health"))
                .andExpect(jsonPath("$.createdAt").exists());
    }

    @Test
    void createWithoutNameGives400() throws Exception {
        mvc.perform(post("/api/admin/apps").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"healthUrl\":\"http://localhost:9090/h\"}")
                        .with(SecurityMockMvcRequestPostProcessors.httpBasic("admin", PASSWORD)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createWithInvalidHealthUrlGives400() throws Exception {
        mvc.perform(post("/api/admin/apps").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"svc\",\"healthUrl\":\"ftp://localhost/x\"}")
                        .with(SecurityMockMvcRequestPostProcessors.httpBasic("admin", PASSWORD)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void healthUrlWithCredentialsGives400() throws Exception {
        mvc.perform(post("/api/admin/apps").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"svc\","
                                + "\"healthUrl\":\"http://user:pass@localhost:9090/health\"}")
                        .with(SecurityMockMvcRequestPostProcessors.httpBasic("admin", PASSWORD)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createDuplicateApplicationGives409() throws Exception {
        when(repository.insertApp(anyString(), anyString(), anyString()))
                .thenThrow(new org.springframework.dao.DuplicateKeyException("duplicate"));
        mvc.perform(post("/api/admin/apps").contentType(MediaType.APPLICATION_JSON)
                        .content(APP_JSON)
                        .with(SecurityMockMvcRequestPostProcessors.httpBasic("admin", PASSWORD)))
                .andExpect(status().isConflict());
    }

    @Test
    void deleteExistingApplicationGives204() throws Exception {
        when(repository.deleteApp(3L)).thenReturn(true);
        mvc.perform(delete("/api/admin/apps/3")
                        .with(SecurityMockMvcRequestPostProcessors.httpBasic("admin", PASSWORD)))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteMissingApplicationGives404() throws Exception {
        when(repository.deleteApp(99L)).thenReturn(false);
        mvc.perform(delete("/api/admin/apps/99")
                        .with(SecurityMockMvcRequestPostProcessors.httpBasic("admin", PASSWORD)))
                .andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------- статистика

    @Test
    void uptimeReturnsStatisticInJsonFormat() throws Exception {
        when(repository.findApp(3L)).thenReturn(Optional.of(APP));
        when(repository.range(3L, FROM, TO)).thenReturn(List.of(
                new CheckPoint(FROM.minusSeconds(60), false, "OK"),
                new CheckPoint(FROM.plusSeconds(3060), true, "REPORTED_DOWN"),
                new CheckPoint(FROM.plusSeconds(3472), false, "OK")));
        mvc.perform(get("/api/stats/uptime")
                        .param("appId", "3")
                        .param("from", FROM.toString())
                        .param("to", TO.toString())
                        .with(SecurityMockMvcRequestPostProcessors.httpBasic("reader", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.appId").value(3))
                .andExpect(jsonPath("$.appName").value("demo-service"))
                .andExpect(jsonPath("$.totalMs").value(3600000))
                .andExpect(jsonPath("$.downtimeMs").value(412000))
                .andExpect(jsonPath("$.uptimePercent").value(88.56))
                .andExpect(jsonPath("$.checks.UP").value(2))
                .andExpect(jsonPath("$.checks.DOWN").value(1))
                .andExpect(jsonPath("$.downtimes.length()").value(1))
                .andExpect(jsonPath("$.downtimes[0].durationMs").value(412000))
                .andExpect(jsonPath("$.downtimes[0].reason").value("REPORTED_DOWN"));
    }

    @Test
    void uptimeOfUnknownApplicationGives404() throws Exception {
        when(repository.findApp(404L)).thenReturn(Optional.empty());
        mvc.perform(get("/api/stats/uptime")
                        .param("appId", "404")
                        .param("from", FROM.toString())
                        .param("to", TO.toString())
                        .with(SecurityMockMvcRequestPostProcessors.httpBasic("admin", PASSWORD)))
                .andExpect(status().isNotFound());
    }

    @Test
    void uptimeWithoutObservationsGives422() throws Exception {
        when(repository.findApp(3L)).thenReturn(Optional.of(APP));
        when(repository.range(3L, FROM, TO)).thenReturn(List.of());
        mvc.perform(get("/api/stats/uptime")
                        .param("appId", "3")
                        .param("from", FROM.toString())
                        .param("to", TO.toString())
                        .with(SecurityMockMvcRequestPostProcessors.httpBasic("admin", PASSWORD)))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void uptimeWithInvalidPeriodGives400() throws Exception {
        mvc.perform(get("/api/stats/uptime")
                        .param("appId", "3")
                        .param("from", "not-a-date")
                        .param("to", TO.toString())
                        .with(SecurityMockMvcRequestPostProcessors.httpBasic("admin", PASSWORD)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void statusReturnsActuatorHealthFormat() throws Exception {
        when(repository.findApp(3L)).thenReturn(Optional.of(APP));
        when(repository.lastCheck(3L)).thenReturn(Optional.of(
                new MonitorRepository.CheckInfo(FROM, "UP", "OK", 200, 15)));
        mvc.perform(get("/api/stats/status").param("appId", "3")
                        .with(SecurityMockMvcRequestPostProcessors.httpBasic("reader", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.details.appId").value(3))
                .andExpect(jsonPath("$.details.reason").value("OK"))
                .andExpect(jsonPath("$.details.durationMs").value(15));
    }

    @Test
    void downtimesReturnListOfPeriods() throws Exception {
        when(repository.findApp(3L)).thenReturn(Optional.of(APP));
        when(repository.listDowntimes(anyLong(), any(), any())).thenReturn(List.of(
                new DowntimeWindow(FROM.plusSeconds(600), FROM.plusSeconds(1012),
                        412000, "TIMEOUT")));
        mvc.perform(get("/api/stats/downtimes")
                        .param("appId", "3")
                        .param("from", FROM.toString())
                        .param("to", TO.toString())
                        .with(SecurityMockMvcRequestPostProcessors.httpBasic("admin", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].durationMs").value(412000))
                .andExpect(jsonPath("$[0].reason").value("TIMEOUT"));
    }

    // ------------------------------------------------------- прочие маршруты

    @Test
    void unknownRouteIsDenied() throws Exception {
        // неизвестный маршрут внутри API — 404, вне перечня маршрутов — 403
        mvc.perform(get("/api/unknown")
                        .with(SecurityMockMvcRequestPostProcessors.httpBasic("admin", PASSWORD)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/dashboard")
                        .with(SecurityMockMvcRequestPostProcessors.httpBasic("admin", PASSWORD)))
                .andExpect(status().isForbidden());
    }
}
