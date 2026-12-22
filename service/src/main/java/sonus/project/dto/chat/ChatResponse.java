package sonus.project.dto.chat;

import sonus.project.dto.concert.ConcertSummaryResponse;
import sonus.project.dto.user.UserSummaryResponse;
import sonus.project.entity.ChatMember;
import sonus.project.entity.ChatRoom;
import sonus.project.entity.ChatType;
import sonus.project.entity.User;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public record ChatResponse(
        UUID id,
        ChatType type,
        String title,
        String description,
        ConcertSummaryResponse concert,
        UserSummaryResponse createdBy,
        List<UserSummaryResponse> members,
        Instant createdAt,
        Instant updatedAt,
        MessageResponse lastMessage,
        long unreadCount
) {

    public static ChatResponse from(ChatRoom chat, List<ChatMember> members) {
        return from(chat, members, null, 0);
    }

    public static ChatResponse from(
            ChatRoom chat,
            List<ChatMember> members,
            MessageResponse lastMessage,
            long unreadCount
    ) {
        List<UserSummaryResponse> memberResponses = members.stream()
                .map(ChatMember::getUser)
                .sorted(Comparator
                        .comparing(User::getLastName)
                        .thenComparing(User::getFirstName))
                .map(UserSummaryResponse::from)
                .toList();

        return new ChatResponse(
                chat.getId(),
                chat.getType(),
                chat.getTitle(),
                chat.getDescription(),
                chat.getConcert() == null ? null : ConcertSummaryResponse.from(chat.getConcert()),
                UserSummaryResponse.from(chat.getCreatedBy()),
                memberResponses,
                chat.getCreatedAt(),
                chat.getUpdatedAt(),
                lastMessage,
                unreadCount
        );
    }
}
