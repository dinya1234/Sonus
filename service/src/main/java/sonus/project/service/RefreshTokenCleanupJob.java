package sonus.project.service;

import sonus.project.repository.RefreshTokenRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Component
public class RefreshTokenCleanupJob {

    private static final int MAX_BATCHES_PER_RUN = 100;

    private final RefreshTokenRepository refreshTokenRepository;
    private final int batchSize;

    public RefreshTokenCleanupJob(
            RefreshTokenRepository refreshTokenRepository,
            @Value("${app.security.refresh-cleanup.batch-size:500}") int batchSize
    ) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.batchSize = Math.max(1, batchSize);
    }

    @Scheduled(
            fixedDelayString = "${app.security.refresh-cleanup.fixed-delay-ms:3600000}",
            initialDelayString = "${app.security.refresh-cleanup.initial-delay-ms:3600000}"
    )
    @Transactional
    public void deleteExpired() {
        Instant now = Instant.now();
        for (int batch = 0; batch < MAX_BATCHES_PER_RUN; batch++) {
            if (refreshTokenRepository.deleteExpired(now, batchSize) < batchSize) {
                return;
            }
        }
    }
}
