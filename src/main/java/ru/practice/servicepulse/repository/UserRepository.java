package ru.practice.servicepulse.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ru.practice.servicepulse.domain.AppUser;

import java.util.List;
import java.util.Optional;

/** Доступ к учётным записям пользователей (таблица app_users). */
@Repository
public class UserRepository {

    private final JdbcTemplate jdbc;

    public UserRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<AppUser> findByUsername(String username) {
        List<AppUser> found = jdbc.query(
                "SELECT username, password_hash, role FROM app_users WHERE username = ?",
                (rs, rowNum) -> new AppUser(
                        rs.getString("username"),
                        rs.getString("password_hash"),
                        rs.getString("role")),
                username);
        return found.stream().findFirst();
    }

    public boolean exists(String username) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM app_users WHERE username = ?", Integer.class, username);
        return count != null && count > 0;
    }

    /** Создаёт учётную запись, если она ещё не зарегистрирована. */
    public void insertIfAbsent(String username, String passwordHash, String role) {
        jdbc.update(
                "INSERT INTO app_users (username, password_hash, role) "
                        + "SELECT ?, ?, ? WHERE NOT EXISTS "
                        + "(SELECT 1 FROM app_users WHERE username = ?)",
                username, passwordHash, role, username);
    }
}
