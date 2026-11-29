package gng.project.service;

import java.util.UUID;

public record RedisChatEventEnvelope(String type, UUID chatId, String payload) {
}
