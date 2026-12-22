package sonus.project.service;

import sonus.project.common.validation.PasswordPolicy;
import sonus.project.common.validation.ValidationUtils;
import sonus.project.config.AdminBootstrapProperties;
import sonus.project.entity.User;
import sonus.project.exception.BadRequestException;
import sonus.project.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Optional;

@Service
public class AdminBootstrapService implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapService.class);
    private static final String DEFAULT_NAME = "Admin";
    private static final int MAX_NAME_LENGTH = 100;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AdminBootstrapProperties properties;

    public AdminBootstrapService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AdminBootstrapProperties properties
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        bootstrap();
    }

    void bootstrap() {
        String email = normalizeEmail(properties.email());
        if (email == null) {
            log.debug("Admin bootstrap skipped: BOOTSTRAP_ADMIN_EMAIL is not set");
            return;
        }

        if (userRepository.existsByAdminTrue()) {
            log.info("Admin bootstrap skipped: administrator already exists");
            return;
        }

        Optional<User> existing = userRepository.findByEmailIgnoreCase(email);
        if (existing.isPresent()) {
            throw new IllegalStateException(
                    "Не удалось создать первого администратора: пользователь с email " + email
                            + " уже существует, но не является администратором. "
                            + "Назначьте флаг is_admin вручную или укажите другой BOOTSTRAP_ADMIN_EMAIL."
            );
        }

        String password = requirePassword();
        String firstName = requireName(
                properties.firstName(),
                "BOOTSTRAP_ADMIN_FIRST_NAME",
                DEFAULT_NAME
        );
        String lastName = requireName(
                properties.lastName(),
                "BOOTSTRAP_ADMIN_LAST_NAME",
                DEFAULT_NAME
        );

        User admin = new User();
        admin.setEmail(email);
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setFirstName(firstName);
        admin.setLastName(lastName);
        admin.setAdmin(true);

        try {
            userRepository.saveAndFlush(admin);
        } catch (DataIntegrityViolationException exception) {
                                    if (userRepository.existsByAdminTrue()) {
                log.info("Admin bootstrap skipped: administrator created by concurrent start");
                return;
            }
            Optional<User> concurrent = userRepository.findByEmailIgnoreCase(email);
            if (concurrent.isPresent() && concurrent.get().isAdmin()) {
                log.info("Admin bootstrap skipped: concurrent start created administrator {}", email);
                return;
            }
            throw new IllegalStateException(
                    "Не удалось создать первого администратора: email " + email + " уже занят",
                    exception
            );
        }

        log.info("Bootstrap administrator created: {}", email);
    }

    private String normalizeEmail(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return ValidationUtils.requireEmail(value);
        } catch (BadRequestException exception) {
            throw new IllegalStateException(
                    "Некорректный BOOTSTRAP_ADMIN_EMAIL: " + exception.getMessage(),
                    exception
            );
        }
    }

    private String requirePassword() {
        String password;
        try {
            password = PasswordPolicy.require(properties.password());
        } catch (BadRequestException exception) {
            throw new IllegalStateException(
                    "Некорректный BOOTSTRAP_ADMIN_PASSWORD: " + exception.getMessage(),
                    exception
            );
        }
        String normalized = password.trim().toLowerCase(Locale.ROOT);
        if (normalized.startsWith("change-me") || normalized.startsWith("dev-only")) {
            throw new IllegalStateException(
                    "Некорректный BOOTSTRAP_ADMIN_PASSWORD: не используйте значение по умолчанию"
            );
        }
        return password;
    }

    private String requireName(String value, String propertyName, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        String trimmed = value.trim();
        if (trimmed.length() > MAX_NAME_LENGTH) {
            throw new IllegalStateException(
                    propertyName + " не может быть длиннее " + MAX_NAME_LENGTH + " символов"
            );
        }
        return trimmed;
    }
}
