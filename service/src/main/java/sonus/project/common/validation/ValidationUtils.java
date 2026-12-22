package sonus.project.common.validation;

import sonus.project.exception.BadRequestException;
import org.springframework.data.domain.PageRequest;

import java.util.Locale;
import java.util.regex.Pattern;

public final class ValidationUtils {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final int MAX_PAGE_SIZE = 100;

    private ValidationUtils() {
    }

    public static String requireText(String value, String fieldName, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new BadRequestException("VALIDATION_ERROR", fieldName + " не может быть пустым");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new BadRequestException(
                    "VALIDATION_ERROR",
                    fieldName + " не может быть длиннее " + maxLength + " символов"
            );
        }
        return trimmed;
    }

    public static String optionalText(String value, String fieldName, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new BadRequestException(
                    "VALIDATION_ERROR",
                    fieldName + " не может быть длиннее " + maxLength + " символов"
            );
        }
        return trimmed;
    }

    public static String requireEmail(String value) {
        String email = requireText(value, "Email", 255).toLowerCase(Locale.ROOT);
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            throw new BadRequestException("VALIDATION_ERROR", "Некорректный email");
        }
        return email;
    }

    public static <T> T requireField(T value, String fieldName) {
        if (value == null) {
            throw new BadRequestException("VALIDATION_ERROR", fieldName + " обязателен");
        }
        return value;
    }

    public static PageRequest pageRequest(int page, int size) {
        if (page < 0) {
            throw new BadRequestException(
                    "VALIDATION_ERROR",
                    "Номер страницы не может быть отрицательным"
            );
        }
        if (size < 1) {
            throw new BadRequestException(
                    "VALIDATION_ERROR",
                    "Размер страницы должен быть положительным"
            );
        }
        return PageRequest.of(page, Math.min(size, MAX_PAGE_SIZE));
    }
}
