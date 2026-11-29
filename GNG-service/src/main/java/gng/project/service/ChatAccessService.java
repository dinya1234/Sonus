package gng.project.service;

import gng.project.entity.ChatRoom;
import gng.project.entity.ChatType;
import gng.project.entity.User;
import gng.project.exception.ConflictException;
import gng.project.exception.ForbiddenException;
import gng.project.exception.NotFoundException;
import gng.project.repository.ChatMemberRepository;
import gng.project.repository.ChatRoomRepository;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class ChatAccessService {

    private final ChatRoomRepository chatRoomRepository;
    private final ChatMemberRepository chatMemberRepository;
    private final ConcertAccessService concertAccessService;

    public ChatAccessService(
            ChatRoomRepository chatRoomRepository,
            ChatMemberRepository chatMemberRepository,
            ConcertAccessService concertAccessService
    ) {
        this.chatRoomRepository = chatRoomRepository;
        this.chatMemberRepository = chatMemberRepository;
        this.concertAccessService = concertAccessService;
    }

    public record ChatAccess(User actor, ChatRoom chat) {
    }

    public ChatRoom requireChat(UUID chatId) {
        if (chatId == null) {
            throw new NotFoundException("CHAT_NOT_FOUND", "Чат не найден");
        }
        return chatRoomRepository.findById(chatId)
                .orElseThrow(() -> new NotFoundException("CHAT_NOT_FOUND", "Чат не найден"));
    }

    public ChatAccess requireMember(UUID userId, UUID chatId) {
        User actor = concertAccessService.requireActiveUser(userId);
        if (!actor.isAdmin() && !chatMemberRepository.existsByChatIdAndUserId(chatId, userId)) {
            throw new ForbiddenException("NOT_CHAT_MEMBER", "Вы не участник чата");
        }
        return new ChatAccess(actor, requireChat(chatId));
    }

    public ChatAccess requireGroupManager(UUID userId, UUID chatId) {
        User actor = concertAccessService.requireActiveUser(userId);
        ChatRoom chat = requireChat(chatId);
        if (chat.getType() != ChatType.GROUP) {
            throw new ConflictException(
                    "NOT_GROUP_CHAT",
                    "Действие доступно только для группового чата"
            );
        }
        requireGroupManager(actor, chat);
        return new ChatAccess(actor, chat);
    }

    public ChatAccess requireDeletable(UUID userId, UUID chatId) {
        User actor = concertAccessService.requireActiveUser(userId);
        ChatRoom chat = requireChat(chatId);

        if (actor.isAdmin()) {
            return new ChatAccess(actor, chat);
        }
        if (chat.getType() == ChatType.GROUP) {
            requireGroupManager(actor, chat);
        } else if (!chat.getCreatedBy().getId().equals(userId)) {
            throw new ForbiddenException(
                    "ACCESS_DENIED",
                    "Удалить личный чат может только его создатель"
            );
        }
        return new ChatAccess(actor, chat);
    }

    private void requireGroupManager(User actor, ChatRoom chat) {
        if (actor.isAdmin()) {
            return;
        }
        if (chat.getConcert() != null) {
            concertAccessService.requireManagerOfConcert(
                    actor.getId(),
                    chat.getConcert().getId()
            );
            return;
        }
        if (!actor.isManager()) {
            throw new ForbiddenException(
                    "MANAGER_REQUIRED",
                    "Действие доступно только менеджеру или администратору"
            );
        }
    }
}
