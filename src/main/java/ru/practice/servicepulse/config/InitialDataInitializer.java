package ru.practice.servicepulse.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import ru.practice.servicepulse.repository.UserRepository;

/**
 * Создаёт при первом запуске две учётные записи: admin (роль администратора)
 * и reader (роль пользователя API). Значения паролей берутся из переменных
 * окружения. Существующие записи при повторном запуске не перезаписываются.
 */
@Component
public class InitialDataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(InitialDataInitializer.class);

    static final int MIN_PASSWORD_LENGTH = 8;

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final MonitorProperties properties;

    public InitialDataInitializer(UserRepository users, PasswordEncoder encoder,
                                  MonitorProperties properties) {
        this.users = users;
        this.encoder = encoder;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        boolean createAdmin = !users.exists("admin");
        boolean createReader = !users.exists("reader");
        if (!createAdmin && !createReader) {
            return;
        }

        String adminPassword = properties.getAdminPassword();
        String readerPassword = properties.getReaderPassword();

        if (createAdmin) {
            validate("MONITOR_ADMIN_PASSWORD", adminPassword);
        }
        if (createReader) {
            validate("MONITOR_READER_PASSWORD", readerPassword);
        }
        if (createAdmin && createReader && adminPassword.equals(readerPassword)) {
            throw new IllegalStateException(
                    "MONITOR_ADMIN_PASSWORD и MONITOR_READER_PASSWORD должны различаться");
        }

        if (createAdmin) {
            users.insertIfAbsent("admin", encoder.encode(adminPassword), "ADMIN");
            log.info("Created user 'admin' with role ADMIN");
        }
        if (createReader) {
            users.insertIfAbsent("reader", encoder.encode(readerPassword), "API_USER");
            log.info("Created user 'reader' with role API_USER");
        }
    }

    private static void validate(String variable, String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalStateException("Variable " + variable
                    + " must contain a password of at least "
                    + MIN_PASSWORD_LENGTH + " characters");
        }
    }
}
