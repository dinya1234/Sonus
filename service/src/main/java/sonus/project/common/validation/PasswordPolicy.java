package sonus.project.common.validation;

import sonus.project.exception.BadRequestException;

import java.nio.charset.StandardCharsets;

public final class PasswordPolicy {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_BYTES = 72;

    private PasswordPolicy() {
    }

    public static String require(String value) {
        if (value == null || value.isBlank()) {
            throw new BadRequestException("VALIDATION_ERROR", "Пароль не может быть пустым");
        }
        if (value.length() < MIN_LENGTH) {
            throw new BadRequestException(
                    "VALIDATION_ERROR",
                    "Пароль должен содержать минимум " + MIN_LENGTH + " символов"
            );
        }
        if (value.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new BadRequestException(
                    "VALIDATION_ERROR",
                    "Пароль не может быть длиннее " + MAX_BYTES + " байт"
            );
        }
        return value;
    }
}
