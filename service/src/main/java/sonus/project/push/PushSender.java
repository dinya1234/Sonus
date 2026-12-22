package sonus.project.push;

public interface PushSender {

    SendResult send(PushMessage message);

    enum SendResult {
        SENT,
        SKIPPED,
        INVALID_TOKEN
    }
}
