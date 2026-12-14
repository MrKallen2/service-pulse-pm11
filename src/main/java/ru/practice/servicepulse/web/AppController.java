package ru.practice.servicepulse.web;

import jakarta.validation.Valid;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.practice.servicepulse.domain.App;
import ru.practice.servicepulse.domain.AppRequest;
import ru.practice.servicepulse.repository.MonitorRepository;

import java.security.Principal;
import java.time.Instant;
import java.util.List;

/**
 * Управление списком наблюдаемых приложений и выдача списка для чтения.
 * Операции конфигурирования доступны только администратору.
 */
@RestController
@RequestMapping("/api")
public class AppController {

    private final MonitorRepository repository;

    public AppController(MonitorRepository repository) {
        this.repository = repository;
    }

    /** Регистрация приложения (только администратор). */
    @PostMapping("/admin/apps")
    public ResponseEntity<AppView> create(@Valid @RequestBody AppRequest request,
                                          Principal principal) {
        try {
            App app = repository.insertApp(request.name(), request.healthUrl(),
                    principal.getName());
            return ResponseEntity.status(HttpStatus.CREATED).body(AppView.from(app));
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Application with this name or health URL already exists");
        }
    }

    /** Список зарегистрированных приложений (администратор). */
    @GetMapping("/admin/apps")
    public List<AppView> adminList() {
        return repository.listApps().stream().map(AppView::from).toList();
    }

    /** Удаление приложения (администратор). */
    @DeleteMapping("/admin/apps/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        if (!repository.deleteApp(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Application " + id + " is not registered");
        }
        return ResponseEntity.noContent().build();
    }

    /** Список приложений для чтения (администратор и пользователь API). */
    @GetMapping("/apps")
    public List<AppView> list() {
        return repository.listApps().stream().map(AppView::from).toList();
    }

    /** Представление приложения в ответе программного интерфейса. */
    public record AppView(long id, String name, String healthUrl, Instant createdAt) {

        static AppView from(App app) {
            return new AppView(app.id(), app.name(), app.healthUrl(), app.createdAt());
        }
    }
}
