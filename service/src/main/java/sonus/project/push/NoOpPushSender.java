package sonus.project.push;

import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "app.push", name = "enabled", havingValue = "false", matchIfMissing = true)
public class NoOpPushSender implements PushSender {

    private static final Logger log = LoggerFactory.getLogger(NoOpPushSender.class);

    private final MeterRegistry meterRegistry;

    public NoOpPushSender(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    @Override
    public SendResult send(PushMessage message) {
        log.debug("Push отключён, уведомление не отправлено");
        meterRegistry.counter("push.skipped.disabled").increment();
        return SendResult.SKIPPED;
    }
}
