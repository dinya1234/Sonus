package sonus.project.push;

import sonus.project.dto.chat.ChatEventResponse;
import sonus.project.dto.chat.ChatEventType;
import sonus.project.dto.user.UserSummaryResponse;
import sonus.project.entity.ChatMember;
import sonus.project.entity.DeviceToken;
import sonus.project.repository.ChatMemberRepository;
import sonus.project.repository.DeviceTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class PushNotificationListener {

    private static final Logger log = LoggerFactory.getLogger(PushNotificationListener.class);

    private final ChatMemberRepository chatMemberRepository;
    private final DeviceTokenRepository deviceTokenRepository;
    private final PushSender pushSender;

    public PushNotificationListener(
            ChatMemberRepository chatMemberRepository,
            DeviceTokenRepository deviceTokenRepository,
            PushSender pushSender
    ) {
        this.chatMemberRepository = chatMemberRepository;
        this.deviceTokenRepository = deviceTokenRepository;
        this.pushSender = pushSender;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onChatEvent(ChatEventResponse event) {
        try {
            if (event.type() != ChatEventType.MESSAGE_CREATED
                    || event.message() == null
                    || event.message().sender() == null) {
                return;
            }
            sendToRecipients(event);
        } catch (Exception exception) {
            log.warn("Не удалось подготовить push для чата {}", event.chatId(), exception);
        }
    }

    private void sendToRecipients(ChatEventResponse event) {
        UUID authorId = event.message().sender().id();
        List<UUID> recipientIds = chatMemberRepository.findByChatId(event.chatId()).stream()
                .map(ChatMember::getUser)
                .filter(user -> !user.isBlocked())
                .map(user -> user.getId())
                .filter(id -> !id.equals(authorId))
                .distinct()
                .toList();
        if (recipientIds.isEmpty()) {
            return;
        }

        String title = senderTitle(event.message().sender());
        String body = messageBody(event);
        Map<String, String> data = Map.of(
                "type", event.type().name(),
                "chatId", event.chatId().toString(),
                "messageId", event.message().id().toString(),
                "senderId", authorId.toString()
        );
        for (DeviceToken token : deviceTokenRepository.findByUserIdIn(recipientIds)) {
            try {
                PushSender.SendResult result = pushSender.send(
                        new PushMessage(token.getToken(), title, body, data)
                );
                if (result == PushSender.SendResult.INVALID_TOKEN) {
                    deviceTokenRepository.deleteById(token.getId());
                }
            } catch (Exception exception) {
                log.warn("Ошибка отправки push на устройство {}", token.getId(), exception);
            }
        }
    }

    private String senderTitle(UserSummaryResponse sender) {
        String name = ((sender.firstName() == null ? "" : sender.firstName()) + " "
                + (sender.lastName() == null ? "" : sender.lastName())).trim();
        return name.isEmpty() ? "Новое сообщение" : name;
    }

    private String messageBody(ChatEventResponse event) {
        String text = event.message().text();
        if (text != null && !text.isBlank()) {
            return text;
        }
        return event.message().attachments() != null && !event.message().attachments().isEmpty()
                ? "Вложение"
                : "Новое сообщение";
    }
}
