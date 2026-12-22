package sonus.project.controller;

import sonus.project.dto.chat.ChatResponse;
import sonus.project.dto.chat.MessagePageResponse;
import sonus.project.dto.common.PageResponse;
import sonus.project.security.CurrentUserService;
import sonus.project.service.ChatService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/chats")
public class AdminChatController {

    private final ChatService chatService;
    private final CurrentUserService currentUserService;

    public AdminChatController(ChatService chatService, CurrentUserService currentUserService) {
        this.chatService = chatService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public PageResponse<ChatResponse> listAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return chatService.listAll(currentUserService.requireUserId(), page, size);
    }

    @GetMapping("/search")
    public PageResponse<ChatResponse> searchChats(
            @RequestParam String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return chatService.searchAll(currentUserService.requireUserId(), query, page, size);
    }

    @GetMapping("/messages/search")
    public MessagePageResponse searchMessages(
            @RequestParam String query,
            @RequestParam(required = false) UUID chatId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return chatService.searchMessagesAsAdmin(
                currentUserService.requireUserId(),
                query,
                chatId,
                page,
                size
        );
    }

    @GetMapping("/{chatId}/messages")
    public MessagePageResponse listMessages(
            @PathVariable UUID chatId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return chatService.listMessagesAsAdmin(
                currentUserService.requireUserId(),
                chatId,
                page,
                size
        );
    }
}
