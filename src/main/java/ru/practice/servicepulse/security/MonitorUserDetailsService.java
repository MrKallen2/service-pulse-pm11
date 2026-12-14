package ru.practice.servicepulse.security;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import ru.practice.servicepulse.domain.AppUser;
import ru.practice.servicepulse.repository.UserRepository;

/**
 * Сервис аутентификации: параметризованный запрос к таблице app_users,
 * возврат хэша пароля и роли. Пароль хранится только в виде BCrypt-хэша.
 */
@Service
public class MonitorUserDetailsService implements UserDetailsService {

    private final UserRepository users;

    public MonitorUserDetailsService(UserRepository users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        AppUser user = users.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException(username));
        return User.withUsername(user.username())
                .password(user.passwordHash())
                .roles(user.role())
                .build();
    }
}
