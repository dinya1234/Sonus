package sonus.project.security;

import sonus.project.exception.UnauthorizedException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CurrentUserServiceTest {

    private final CurrentUserService service = new CurrentUserService();

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void returnsCurrentUserId() {
        UUID userId = UUID.randomUUID();
        UserPrincipal principal = new UserPrincipal(userId, "test@example.com", false, false);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.authorities())
        );

        assertThat(service.requireUserId()).isEqualTo(userId);
    }

    @Test
    void rejectsAnonymousOrMissingAuthentication() {
        assertThatThrownBy(service::requirePrincipal)
                .isInstanceOfSatisfying(UnauthorizedException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("UNAUTHORIZED"));
    }

    @Test
    void rejectsAuthenticationWithUnexpectedPrincipal() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("anonymous", null, List.of())
        );

        assertThatThrownBy(service::requirePrincipal)
                .isInstanceOfSatisfying(UnauthorizedException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("UNAUTHORIZED"));
    }
}
