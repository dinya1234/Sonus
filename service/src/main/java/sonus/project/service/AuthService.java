package sonus.project.service;

import sonus.project.common.validation.PasswordPolicy;
import sonus.project.common.validation.ValidationUtils;
import sonus.project.dto.auth.AuthResponse;
import sonus.project.dto.auth.LoginRequest;
import sonus.project.dto.auth.RefreshTokenRequest;
import sonus.project.dto.auth.RegisterRequest;
import sonus.project.dto.user.UserResponse;
import sonus.project.entity.RefreshToken;
import sonus.project.entity.User;
import sonus.project.exception.ConflictException;
import sonus.project.exception.ForbiddenException;
import sonus.project.exception.UnauthorizedException;
import sonus.project.repository.UserRepository;
import sonus.project.security.JwtService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class AuthService {

    private static final String TOKEN_TYPE = "Bearer";
    private static final String DUMMY_PASSWORD_HASH =
            "$2a$12$R9h/cIPz0gi.URNNX3kh2OPST9/PgBkqquzi.Ss7KIUgO2t0jWMUW";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            RefreshTokenService refreshTokenService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        RegisterRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");
        String email = ValidationUtils.requireEmail(safeRequest.email());
        String password = PasswordPolicy.require(safeRequest.password());
        String firstName = ValidationUtils.requireText(safeRequest.firstName(), "Имя", 100);
        String lastName = ValidationUtils.requireText(safeRequest.lastName(), "Фамилия", 100);
        String phone = ValidationUtils.optionalText(safeRequest.phone(), "Телефон", 30);

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("EMAIL_ALREADY_EXISTS", "Пользователь с таким email уже существует");
        }

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setPhone(phone);

        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException("EMAIL_ALREADY_EXISTS", "Пользователь с таким email уже существует");
        }

        return issueTokens(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        LoginRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");
        String email = ValidationUtils.requireEmail(safeRequest.email());
        String password = ValidationUtils.requireField(safeRequest.password(), "Пароль");

        User user = userRepository.findByEmailIgnoreCase(email)
                .orElse(null);

        if (user == null) {
                                    passwordEncoder.matches(password, DUMMY_PASSWORD_HASH);
            throw new UnauthorizedException("INVALID_CREDENTIALS", "Неверный email или пароль");
        }

        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new UnauthorizedException("INVALID_CREDENTIALS", "Неверный email или пароль");
        }

        if (user.isBlocked()) {
            throw new ForbiddenException("USER_BLOCKED", "Пользователь заблокирован");
        }

        return issueTokens(user);
    }

    @Transactional
    public AuthResponse refresh(RefreshTokenRequest request) {
        RefreshTokenRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");
        String refreshToken = ValidationUtils.requireText(
                safeRequest.refreshToken(),
                "Refresh-токен",
                4096
        );

        UUID userId = jwtService.parseRefreshToken(refreshToken);
        RefreshToken storedToken = refreshTokenService.findByRawToken(refreshToken)
                .orElseThrow(AuthService::invalidToken);

        if (storedToken.isRevoked()) {
                                    throw invalidToken();
        }

        if (storedToken.isExpired(Instant.now())) {
            throw invalidToken();
        }

        if (!storedToken.getUser().getId().equals(userId)) {
            throw invalidToken();
        }

        User user = userRepository.findById(userId)
                .orElseThrow(AuthService::invalidToken);

        if (user.isBlocked()) {
            throw new ForbiddenException("USER_BLOCKED", "Пользователь заблокирован");
        }

        if (!refreshTokenService.consume(storedToken)) {
                        throw invalidToken();
        }

        return issueTokens(user);
    }

    @Transactional
    public void logout(RefreshTokenRequest request) {
        RefreshTokenRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");
        String refreshToken = ValidationUtils.requireText(
                safeRequest.refreshToken(),
                "Refresh-токен",
                4096
        );
        refreshTokenService.revoke(refreshToken);
    }

    private AuthResponse issueTokens(User user) {
        JwtService.IssuedToken accessToken = jwtService.createAccessToken(user.getId());
        JwtService.IssuedToken refreshToken = jwtService.createRefreshToken(user.getId());

        refreshTokenService.store(user, refreshToken.value(), refreshToken.expiresAt());

        return new AuthResponse(
                accessToken.value(),
                refreshToken.value(),
                TOKEN_TYPE,
                jwtService.accessTokenTtlSeconds(),
                UserResponse.from(user)
        );
    }

    private static UnauthorizedException invalidToken() {
        return new UnauthorizedException("INVALID_TOKEN", "Токен недействителен");
    }
}
