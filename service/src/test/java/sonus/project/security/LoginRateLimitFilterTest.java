package sonus.project.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoginRateLimitFilterTest {

    @Mock
    private SecurityProblemWriter problemWriter;

    @Mock
    private FilterChain filterChain;

    @Test
    void allowsRequestsWithinLimit() throws Exception {
        LoginRateLimitFilter filter = new LoginRateLimitFilter(problemWriter, 2, Duration.ofMinutes(1));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(loginRequest(), response, filterChain);
        filter.doFilter(loginRequest(), response, filterChain);

        verify(filterChain, times(2)).doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
        verify(problemWriter, never()).write(
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                anyString(),
                anyString()
        );
    }

    @Test
    void rejectsRequestsAboveLimit() throws Exception {
        LoginRateLimitFilter filter = new LoginRateLimitFilter(problemWriter, 1, Duration.ofMinutes(1));
        MockHttpServletRequest request = loginRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        doAnswer(invocation -> {
            invocation.<MockHttpServletResponse>getArgument(1).setStatus(HttpStatus.UNAUTHORIZED.value());
            return null;
        }).when(filterChain).doFilter(any(), any());

        filter.doFilter(request, response, filterChain);
        filter.doFilter(request, response, filterChain);

        verify(filterChain, times(1)).doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
        verify(problemWriter).write(
                eq(request),
                eq(response),
                eq(HttpStatus.TOO_MANY_REQUESTS),
                eq("TOO_MANY_REQUESTS"),
                anyString()
        );
    }

    @Test
    void nonLoginRequestsAreNotLimited() throws Exception {
        LoginRateLimitFilter filter = new LoginRateLimitFilter(problemWriter, 1, Duration.ofMinutes(1));
        MockHttpServletRequest request = loginRequest();
        request.setMethod("GET");

        filter.doFilter(request, new MockHttpServletResponse(), filterChain);
        filter.doFilter(request, new MockHttpServletResponse(), filterChain);

        verify(filterChain, times(2)).doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void ignoresForwardedClientIpHeaders() throws Exception {
        LoginAttemptStore store = mock(LoginAttemptStore.class);
        when(store.register(anyString(), any(), any()))
                .thenReturn(new LoginAttemptStore.Attempt(1, Instant.now().plusSeconds(60)));
        LoginRateLimitFilter filter = new LoginRateLimitFilter(
                problemWriter, 10, Duration.ofMinutes(1), store);
        MockHttpServletRequest request = loginRequest();
        request.addHeader("X-Forwarded-For", "198.51.100.7, 203.0.113.10");
        request.addHeader("X-Real-IP", "198.51.100.8");

        filter.doFilter(request, new MockHttpServletResponse(), filterChain);

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(store).register(keyCaptor.capture(), any(), any());
                assertThat(keyCaptor.getValue()).isEqualTo("203.0.113.10");
    }

    @Test
    void matrixParametersDoNotBypassLimit() throws Exception {
        LoginRateLimitFilter filter = new LoginRateLimitFilter(problemWriter, 1, Duration.ofMinutes(1));
        doAnswer(invocation -> {
            invocation.<MockHttpServletResponse>getArgument(1).setStatus(HttpStatus.UNAUTHORIZED.value());
            return null;
        }).when(filterChain).doFilter(any(), any());

        filter.doFilter(loginRequestWithMatrixPath(), new MockHttpServletResponse(), filterChain);
        filter.doFilter(loginRequestWithMatrixPath(), new MockHttpServletResponse(), filterChain);

        verify(filterChain, times(1)).doFilter(any(), any());
    }

    @Test
    void successfulLoginRollsBackAttempt() throws Exception {
        LoginAttemptStore store = mock(LoginAttemptStore.class);
        when(store.register(anyString(), any(), any()))
                .thenReturn(new LoginAttemptStore.Attempt(1, Instant.now().plusSeconds(60)));
        LoginRateLimitFilter filter = new LoginRateLimitFilter(
                problemWriter, 10, Duration.ofMinutes(1), store);
        MockHttpServletRequest request = loginRequest();

        filter.doFilter(request, new MockHttpServletResponse(), filterChain);

        verify(store).rollback(eq("203.0.113.10"), any(Instant.class));
    }

    @Test
    void rollbackFailureDoesNotBreakSuccessfulLogin() throws Exception {
        LoginAttemptStore store = mock(LoginAttemptStore.class);
        when(store.register(anyString(), any(), any()))
                .thenReturn(new LoginAttemptStore.Attempt(1, Instant.now().plusSeconds(60)));
        doThrow(new IllegalStateException("redis down")).when(store).rollback(anyString(), any());
        LoginRateLimitFilter filter = new LoginRateLimitFilter(
                problemWriter, 10, Duration.ofMinutes(1), store);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(loginRequest(), response, filterChain);

        verify(filterChain).doFilter(any(), any());
        verify(problemWriter, never()).write(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void unavailableStoreFailsClosed() throws Exception {
        LoginAttemptStore store = mock(LoginAttemptStore.class);
        when(store.register(anyString(), any(), any())).thenThrow(new IllegalStateException("down"));
        LoginRateLimitFilter filter = new LoginRateLimitFilter(
                problemWriter, 10, Duration.ofMinutes(1), store);
        MockHttpServletRequest request = loginRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, filterChain);

        verify(filterChain, never()).doFilter(any(), any());
        verify(problemWriter).write(
                eq(request),
                eq(response),
                eq(HttpStatus.TOO_MANY_REQUESTS),
                eq("TOO_MANY_REQUESTS"),
                anyString()
        );
    }

    private MockHttpServletRequest loginRequest() {
        return loginRequest(LoginRateLimitFilter.LOGIN_PATH);
    }

    private MockHttpServletRequest loginRequestWithMatrixPath() {
        return loginRequest(LoginRateLimitFilter.LOGIN_PATH + ";jsessionid=attacker");
    }

    private MockHttpServletRequest loginRequest(String requestUri) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", requestUri);
        request.setServletPath(LoginRateLimitFilter.LOGIN_PATH);
        request.setRemoteAddr("203.0.113.10");
        return request;
    }
}
