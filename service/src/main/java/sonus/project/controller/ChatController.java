package sonus.project.controller;

import sonus.project.dto.chat.ChatResponse;
import sonus.project.dto.chat.CreateChatRequest;
import sonus.project.dto.chat.MessagePageResponse;
import sonus.project.dto.chat.MessageResponse;
import sonus.project.dto.chat.SendMessageRequest;
import sonus.project.dto.chat.TypingRequest;
import sonus.project.dto.chat.UpdateChatRequest;
import sonus.project.dto.chat.UpdateMessageRequest;
import sonus.project.dto.chat.UserPresenceResponse;
import sonus.project.dto.common.PageResponse;
import sonus.project.security.CurrentUserService;
import sonus.project.service.ChatService;
import sonus.project.service.DownloadedFile;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/chats")
public class ChatController {

    private final ChatService chatService;
    private final CurrentUserService currentUserService;

    public ChatController(ChatService chatService, CurrentUserService currentUserService) {
        this.chatService = chatService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public PageResponse<ChatResponse> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return chatService.listMine(currentUserService.requireUserId(), page, size);
    }

    @GetMapping("/search")
    public PageResponse<ChatResponse> searchChats(
            @RequestParam String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return chatService.searchMine(currentUserService.requireUserId(), query, page, size);
    }

    @GetMapping("/messages/search")
    public MessagePageResponse searchMessages(
            @RequestParam String query,
            @RequestParam(required = false) UUID chatId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return chatService.searchMessages(
                currentUserService.requireUserId(),
                query,
                chatId,
                page,
                size
        );
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ChatResponse create(@Valid @RequestBody CreateChatRequest request) {
        return chatService.create(currentUserService.requireUserId(), request);
    }

    @GetMapping("/{chatId}")
    public ChatResponse get(@PathVariable UUID chatId) {
        return chatService.get(currentUserService.requireUserId(), chatId);
    }

    @PutMapping("/{chatId}")
    public ChatResponse update(
            @PathVariable UUID chatId,
            @Valid @RequestBody UpdateChatRequest request
    ) {
        return chatService.update(currentUserService.requireUserId(), chatId, request);
    }

    @DeleteMapping("/{chatId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID chatId) {
        chatService.delete(currentUserService.requireUserId(), chatId);
    }

    @PostMapping("/{chatId}/read")
    public ChatResponse markRead(@PathVariable UUID chatId) {
        return chatService.markRead(currentUserService.requireUserId(), chatId);
    }

    @PostMapping("/{chatId}/typing")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setTyping(@PathVariable UUID chatId, @Valid @RequestBody TypingRequest request) {
        chatService.setTyping(currentUserService.requireUserId(), chatId, request);
    }

    @GetMapping("/{chatId}/presence")
    public List<UserPresenceResponse> listPresence(@PathVariable UUID chatId) {
        return chatService.listPresence(currentUserService.requireUserId(), chatId);
    }

    @GetMapping("/{chatId}/messages")
    public MessagePageResponse listMessages(
            @PathVariable UUID chatId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return chatService.listMessages(
                currentUserService.requireUserId(),
                chatId,
                page,
                size
        );
    }

    @PostMapping("/{chatId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse sendMessage(
            @PathVariable UUID chatId,
            @Valid @RequestBody SendMessageRequest request
    ) {
        return chatService.sendMessage(
                currentUserService.requireUserId(),
                chatId,
                request
        );
    }

    @PostMapping(
            value = "/{chatId}/messages/attachments",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse sendMessageWithAttachments(
            @PathVariable UUID chatId,
            @RequestParam(value = "text", required = false) String text,
            @RequestParam("files") List<MultipartFile> files
    ) {
        return chatService.sendMessageWithAttachments(
                currentUserService.requireUserId(),
                chatId,
                text,
                files
        );
    }

    @PutMapping("/{chatId}/messages/{messageId}")
    public MessageResponse editMessage(
            @PathVariable UUID chatId,
            @PathVariable UUID messageId,
            @Valid @RequestBody UpdateMessageRequest request
    ) {
        return chatService.editMessage(
                currentUserService.requireUserId(),
                chatId,
                messageId,
                request
        );
    }

    @DeleteMapping("/{chatId}/messages/{messageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMessage(
            @PathVariable UUID chatId,
            @PathVariable UUID messageId
    ) {
        chatService.deleteMessage(
                currentUserService.requireUserId(),
                chatId,
                messageId
        );
    }

    @GetMapping("/{chatId}/attachments/{attachmentId}")
    public ResponseEntity<Resource> downloadAttachment(
            @PathVariable UUID chatId,
            @PathVariable UUID attachmentId
    ) {
        DownloadedFile file = chatService.downloadAttachment(
                currentUserService.requireUserId(),
                chatId,
                attachmentId
        );
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.fileName(), StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(resolveMediaType(file.contentType()))
                .contentLength(file.sizeBytes())
                .body(file.resource());
    }

    private MediaType resolveMediaType(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
        try {
            return MediaType.parseMediaType(contentType);
        } catch (IllegalArgumentException exception) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }
}
