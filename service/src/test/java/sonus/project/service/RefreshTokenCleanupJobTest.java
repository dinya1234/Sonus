package sonus.project.service;

import sonus.project.repository.RefreshTokenRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenCleanupJobTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Test
    void deletesExpiredTokensInBatchesUntilLastPartialBatch() {
        when(refreshTokenRepository.deleteExpired(any(Instant.class), eq(2)))
                .thenReturn(2, 2, 1);

        new RefreshTokenCleanupJob(refreshTokenRepository, 2).deleteExpired();

        verify(refreshTokenRepository, times(3)).deleteExpired(any(Instant.class), eq(2));
    }

    @Test
    void stopsAfterMaxBatchesPerRun() {
        when(refreshTokenRepository.deleteExpired(any(Instant.class), eq(1)))
                .thenReturn(1);

        new RefreshTokenCleanupJob(refreshTokenRepository, 1).deleteExpired();

        verify(refreshTokenRepository, times(100)).deleteExpired(any(Instant.class), eq(1));
    }
}
