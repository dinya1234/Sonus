package sonus.project.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;

public class LoginRateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(LoginRateLimitFilter.class);

    static final String LOGIN_PATH = "/api/v1/auth/login";

    private final SecurityProblemWriter problemWriter;
    private final int maxAttempts;
    private final Duration window;
    private final LoginAttemptStore store;

    public LoginRateLimitFilter(
            SecurityProblemWriter problemWriter,
            int maxAttempts,
            Duration window
    ) {
        this(problemWriter, maxAttempts, window, new InMemoryLoginAttemptStore());
    }

    public LoginRateLimitFilter(
            SecurityProblemWriter problemWriter,
            int maxAttempts,
            Duration window,
            LoginAttemptStore store
    ) {
        if (maxAttempts <= 0) {
            throw new IllegalArgumentException("Login rate limit max attempts must be positive");
        }
        if (window == null || window.isZero() || window.isNegative()) {
            throw new IllegalArgumentException("Login rate limit window must be positive");
        }
        if (store == null) {
            throw new IllegalArgumentException("Login attempt store is required");
        }
        this.problemWriter = problemWriter;
        this.maxAttempts = maxAttempts;
        this.window = window;
        this.store = store;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!"POST".equals(request.getMethod())) {
            return true;
        }
                        String path = request.getServletPath();
        if (path == null || path.isBlank()) {
            path = request.getRequestURI();
            String contextPath = request.getContextPath();
            if (contextPath != null && !contextPath.isBlank() && path.startsWith(contextPath)) {
                path = path.substring(contextPath.length());
            }
        }
        return !LOGIN_PATH.equals(path) && !(LOGIN_PATH + "/").equals(path);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        Instant now = Instant.now();
        String key = clientKey(request);
        LoginAttemptStore.Attempt current;
        try {
            current = store.register(key, window, now);
        } catch (RuntimeException exception) {
                        log.warn("Login attempt store unavailable, rejecting login request", exception);
            response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(Math.max(1, window.toSeconds())));
            problemWriter.write(
                    request,
                    response,
                    HttpStatus.TOO_MANY_REQUESTS,
                    "TOO_MANY_REQUESTS",
                    "Сервис ограничения входа временно недоступен. Повторите позже."
            );
            return;
        }

        if (current.count() > maxAttempts) {
            long retryAfter = Math.max(1, Duration.between(now, current.resetAt()).toSeconds());
            response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfter));
            problemWriter.write(
                    request,
                    response,
                    HttpStatus.TOO_MANY_REQUESTS,
                    "TOO_MANY_REQUESTS",
                    "Слишком много попыток входа. Повторите позже."
            );
            return;
        }

        filterChain.doFilter(request, response);
        if (response.getStatus() < 400) {
                                    try {
                store.rollback(key, now);
            } catch (RuntimeException exception) {
                log.warn("Login attempt rollback failed for rate limit key", exception);
            }
        }
    }

    private String clientKey(HttpServletRequest request) {
                                String remoteAddress = request.getRemoteAddr();
        return remoteAddress == null || remoteAddress.isBlank() ? "unknown" : remoteAddress;
    }
}
