package gng.project.service;

import gng.project.dto.chat.ChatEventResponse;
import gng.project.dto.chat.ChatTypingEventResponse;
import gng.project.dto.chat.UserPresenceEventResponse;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

@Service
public class ChatEventPublisher {

    private final ApplicationEventPublisher publisher;

    public ChatEventPublisher(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    public void publish(ChatEventResponse event) {
        publisher.publishEvent(event);
    }

    public void publish(ChatTypingEventResponse event) {
        publisher.publishEvent(event);
    }

    public void publish(UserPresenceEventResponse event) {
        publisher.publishEvent(event);
    }
}
