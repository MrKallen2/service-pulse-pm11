package ru.practice.servicepulse.domain;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Запрос на регистрацию наблюдаемого приложения.
 * Адрес проверки состояния должен начинаться с http:// или https://,
 * содержать имя узла и путь, но не содержать учётных данных и фрагмента.
 */
public record AppRequest(
        @NotBlank(message = "не должно быть пустым")
        @Size(max = 100, message = "превышена допустимая длина")
        String name,

        @NotBlank(message = "не должно быть пустым")
        @Size(max = 2048, message = "превышена допустимая длина")
        @Pattern(regexp = "^https?://[A-Za-z0-9.-]+(:[0-9]+)?/[^#\\s]*$",
                message = "должен начинаться с http:// или https://, содержать узел и путь, "
                        + "не содержать учётных данных и фрагмента")
        String healthUrl) {
}
