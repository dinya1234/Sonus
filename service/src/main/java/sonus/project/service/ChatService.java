package sonus.project.service;

import sonus.project.common.validation.ValidationUtils;
import sonus.project.dto.chat.ChatEventResponse;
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
import sonus.project.entity.ChatMember;
import sonus.project.entity.ChatRoom;
import sonus.project.entity.ChatType;
import sonus.project.entity.Concert;
import sonus.project.entity.Message;
import sonus.project.entity.MessageAttachment;
import sonus.project.entity.User;
import sonus.project.exception.BadRequestException;
import sonus.project.exception.ConflictException;
import sonus.project.exception.ForbiddenException;
import sonus.project.exception.NotFoundException;
import sonus.project.repository.ChatMemberRepository;
import sonus.project.repository.ChatRoomRepository;
import sonus.project.repository.MessageAttachmentRepository;
import sonus.project.repository.MessageRepository;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ChatService {

    private static final int MAX_TITLE_LENGTH = 255;
    private static final int MAX_DESCRIPTION_LENGTH = 2000;
    private static final int MAX_MESSAGE_LENGTH = 8000;
    private static final int MAX_ATTACHMENTS = 10;
    private static final int MAX_SEARCH_LENGTH = 200;

    private final ChatRoomRepository chatRoomRepository;
    private final ChatMemberRepository chatMemberRepository;
    private final MessageRepository messageRepository;
    private final MessageAttachmentRepository attachmentRepository;
    private final FileStorage fileStorage;
    private final ConcertAccessService accessService;
    private final ChatAccessService chatAccessService;
    private final ChatEventPublisher eventPublisher;
    private final PresenceService presenceService;

    public ChatService(
            ChatRoomRepository chatRoomRepository,
            ChatMemberRepository chatMemberRepository,
            MessageRepository messageRepository,
            MessageAttachmentRepository attachmentRepository,
            FileStorage fileStorage,
            ConcertAccessService accessService,
            ChatAccessService chatAccessService,
            ChatEventPublisher eventPublisher,
            PresenceService presenceService
    ) {
        this.chatRoomRepository = chatRoomRepository;
        this.chatMemberRepository = chatMemberRepository;
        this.messageRepository = messageRepository;
        this.attachmentRepository = attachmentRepository;
        this.fileStorage = fileStorage;
        this.accessService = accessService;
        this.chatAccessService = chatAccessService;
        this.eventPublisher = eventPublisher;
        this.presenceService = presenceService;
    }

    @Transactional
    public ChatResponse create(UUID actorId, CreateChatRequest request) {
        CreateChatRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");
        ChatType type = ValidationUtils.requireField(safeRequest.type(), "Тип чата");

        return switch (type) {
            case PRIVATE -> createPrivate(actorId, safeRequest);
            case GROUP -> createGroup(actorId, safeRequest);
        };
    }

    @Transactional(readOnly = true)
    public PageResponse<ChatResponse> listMine(UUID actorId, int page, int size) {
        accessService.requireActiveUser(actorId);
        return toResponses(
                chatRoomRepository.findAllByMemberId(actorId, ValidationUtils.pageRequest(page, size)),
                actorId
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<ChatResponse> listAll(UUID actorId, int page, int size) {
        accessService.requireAdmin(actorId);
        return toResponses(
                chatRoomRepository.findAllForListing(ValidationUtils.pageRequest(page, size)),
                null
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<ChatResponse> searchMine(UUID actorId, String query, int page, int size) {
        accessService.requireActiveUser(actorId);
        String pattern = searchPattern(query);
        return toResponses(
                chatRoomRepository.searchByMemberId(
                        actorId,
                        pattern,
                        ValidationUtils.pageRequest(page, size)
                ),
                actorId
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<ChatResponse> searchAll(UUID actorId, String query, int page, int size) {
        accessService.requireAdmin(actorId);
        return toResponses(
                chatRoomRepository.searchForListing(
                        searchPattern(query),
                        ValidationUtils.pageRequest(page, size)
                ),
                null
        );
    }

    @Transactional(readOnly = true)
    public ChatResponse get(UUID actorId, UUID chatId) {
        ChatAccessService.ChatAccess access = chatAccessService.requireMember(actorId, chatId);
        return toResponseList(List.of(access.chat()), actorId).getFirst();
    }

    @Transactional
    public ChatResponse update(UUID actorId, UUID chatId, UpdateChatRequest request) {
        ChatAccessService.ChatAccess access = chatAccessService.requireGroupManager(actorId, chatId);
        ChatRoom chat = access.chat();
        UpdateChatRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");

        if (safeRequest.title() != null) {
            chat.setTitle(ValidationUtils.requireText(safeRequest.title(), "Название", MAX_TITLE_LENGTH));
        }
        if (safeRequest.description() != null) {
            chat.setDescription(ValidationUtils.optionalText(
                    safeRequest.description(),
                    "Описание",
                    MAX_DESCRIPTION_LENGTH
            ));
        }

        if (safeRequest.participantIds() != null) {
            replaceMembers(chat, access.actor(), safeRequest.participantIds());
        }

        return toResponseList(List.of(chat), actorId).getFirst();
    }

    @Transactional
    public void delete(UUID actorId, UUID chatId) {
        ChatRoom chat = chatAccessService.requireDeletable(actorId, chatId).chat();
                        chat = chatRoomRepository.findForUpdate(chat.getId()).orElse(chat);
        List<String> fileKeys = attachmentRepository.findByMessageChatId(chat.getId())
                .stream()
                .map(MessageAttachment::getFileKey)
                .toList();

        chatRoomRepository.delete(chat);
        deleteFilesAfterCommit(fileKeys);
    }

    @Transactional(readOnly = true)
    public MessagePageResponse listMessages(UUID actorId, UUID chatId, int page, int size) {
        ChatRoom chat = chatAccessService.requireMember(actorId, chatId).chat();
        return messagePage(chat.getId(), page, size);
    }

    @Transactional(readOnly = true)
    public MessagePageResponse listMessagesAsAdmin(UUID actorId, UUID chatId, int page, int size) {
        accessService.requireAdmin(actorId);
        ChatRoom chat = chatAccessService.requireChat(chatId);
        return messagePage(chat.getId(), page, size);
    }

    @Transactional(readOnly = true)
    public MessagePageResponse searchMessages(
            UUID actorId,
            String query,
            UUID chatId,
            int page,
            int size
    ) {
        accessService.requireActiveUser(actorId);
        String pattern = searchPattern(query);
        if (chatId != null) {
            chatAccessService.requireMember(actorId, chatId);
        }
        Page<Message> messages = chatId == null
                ? messageRepository.searchMine(
                        pattern,
                        actorId,
                        ValidationUtils.pageRequest(page, size)
                )
                : messageRepository.searchMineInChat(
                        pattern,
                        actorId,
                        chatId,
                        ValidationUtils.pageRequest(page, size)
                );
        return toMessagePage(messages);
    }

    @Transactional(readOnly = true)
    public MessagePageResponse searchMessagesAsAdmin(
            UUID actorId,
            String query,
            UUID chatId,
            int page,
            int size
    ) {
        accessService.requireAdmin(actorId);
        String pattern = searchPattern(query);
        if (chatId != null) {
            chatAccessService.requireChat(chatId);
        }
        Page<Message> messages = chatId == null
                ? messageRepository.searchAll(pattern, ValidationUtils.pageRequest(page, size))
                : messageRepository.searchAllInChat(
                        pattern,
                        chatId,
                        ValidationUtils.pageRequest(page, size)
                );
        return toMessagePage(messages);
    }

    @Transactional
    public MessageResponse sendMessage(UUID actorId, UUID chatId, SendMessageRequest request) {
        ChatAccessService.ChatAccess access = chatAccessService.requireMember(actorId, chatId);
        SendMessageRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");
        String text = ValidationUtils.requireText(
                safeRequest.text(),
                "Текст сообщения",
                MAX_MESSAGE_LENGTH
        );
        return persistMessage(access, text, List.of());
    }

    @Transactional
    public MessageResponse sendMessageWithAttachments(
            UUID actorId,
            UUID chatId,
            String text,
            List<MultipartFile> files
    ) {
        ChatAccessService.ChatAccess access = chatAccessService.requireMember(actorId, chatId);
        if (files == null || files.isEmpty()) {
            throw new BadRequestException("FILE_REQUIRED", "Добавьте хотя бы один файл");
        }
        if (files.size() > MAX_ATTACHMENTS) {
            throw new BadRequestException(
                    "TOO_MANY_ATTACHMENTS",
                    "К одному сообщению можно приложить не более " + MAX_ATTACHMENTS + " файлов"
            );
        }
        String safeText = ValidationUtils.optionalText(text, "Текст сообщения", MAX_MESSAGE_LENGTH);
        return persistMessage(access, safeText, files);
    }

    @Transactional
    public MessageResponse editMessage(
            UUID actorId,
            UUID chatId,
            UUID messageId,
            UpdateMessageRequest request
    ) {
        ChatAccessService.ChatAccess access = chatAccessService.requireMember(actorId, chatId);
        UpdateMessageRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");
        String text = ValidationUtils.requireText(
                safeRequest.text(),
                "Текст сообщения",
                MAX_MESSAGE_LENGTH
        );

        Message message = requireMessage(chatId, messageId);
        requireMessageAuthor(access.actor(), message, "Редактировать можно только свои сообщения");

        message.setText(text);
        message.setEditedAt(Instant.now());
                messageRepository.flush();

        MessageResponse response = MessageResponse.from(
                message,
                attachmentRepository.findByMessageId(message.getId())
        );
        eventPublisher.publish(ChatEventResponse.messageUpdated(chatId, response));
        return response;
    }

    @Transactional
    public void deleteMessage(UUID actorId, UUID chatId, UUID messageId) {
        ChatAccessService.ChatAccess access = chatAccessService.requireMember(actorId, chatId);
        Message message = requireMessage(chatId, messageId);
        requireMessageAuthor(access.actor(), message, "Удалять можно только свои сообщения");

        List<String> fileKeys = attachmentRepository.findByMessageId(messageId)
                .stream()
                .map(MessageAttachment::getFileKey)
                .toList();

        messageRepository.delete(message);
        deleteFilesAfterCommit(fileKeys);
        eventPublisher.publish(ChatEventResponse.messageDeleted(chatId, messageId));
    }

    @Transactional
    public ChatResponse markRead(UUID actorId, UUID chatId) {
        accessService.requireActiveUser(actorId);
        ChatMember member = chatMemberRepository.findByChatIdAndUserId(chatId, actorId)
                .orElseThrow(() -> new ForbiddenException(
                        "NOT_CHAT_MEMBER",
                        "Вы не участник чата"
                ));
        ChatRoom chat = chatAccessService.requireChat(chatId);

        member.setLastReadAt(Instant.now());
        eventPublisher.publish(ChatEventResponse.chatRead(chatId, actorId));
        return toResponseList(List.of(chat), actorId).getFirst();
    }

    public void setTyping(UUID actorId, UUID chatId, TypingRequest request) {
        ChatRoom chat = chatAccessService.requireMember(actorId, chatId).chat();
        TypingRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");
        boolean typing = ValidationUtils.requireField(safeRequest.typing(), "typing");
        presenceService.setTyping(actorId, chat.getId(), typing);
    }

    @Transactional(readOnly = true)
    public List<UserPresenceResponse> listPresence(UUID actorId, UUID chatId) {
        ChatRoom chat = chatAccessService.requireMember(actorId, chatId).chat();
        return chatMemberRepository.findByChatId(chat.getId()).stream()
                .map(member -> presenceService.snapshot(member.getUser().getId()))
                .sorted(Comparator.comparing(UserPresenceResponse::userId))
                .toList();
    }

    @Transactional(readOnly = true)
    public DownloadedFile downloadAttachment(UUID actorId, UUID chatId, UUID attachmentId) {
        chatAccessService.requireMember(actorId, chatId);
        MessageAttachment attachment = attachmentRepository
                .findByIdAndMessageChatId(attachmentId, chatId)
                .orElseThrow(() -> new NotFoundException(
                        "ATTACHMENT_NOT_FOUND",
                        "Вложение не найдено"
                ));

        return new DownloadedFile(
                fileStorage.load(attachment.getFileKey()),
                attachment.getFileName(),
                attachment.getContentType(),
                attachment.getSizeBytes()
        );
    }

    private MessageResponse persistMessage(
            ChatAccessService.ChatAccess access,
            String text,
            List<MultipartFile> files
    ) {
        ChatRoom chat = chatRoomRepository.findForUpdate(access.chat().getId()).orElse(access.chat());

        Message message = new Message();
        message.setChat(chat);
        message.setSender(access.actor());
        message.setText(text);
        messageRepository.save(message);

        List<MessageAttachment> attachments = storeAttachments(chat.getId(), message, files);
        if (!attachments.isEmpty()) {
            try {
                attachmentRepository.saveAll(attachments);
            } catch (RuntimeException exception) {
                                                cleanupFiles(attachments.stream().map(MessageAttachment::getFileKey).toList());
                throw exception;
            }
        }

                chat.markActive();
        touchLastRead(chat.getId(), access.actor().getId());

        MessageResponse response = MessageResponse.from(message, attachments);
        eventPublisher.publish(ChatEventResponse.messageCreated(chat.getId(), response));
        return response;
    }

    private List<MessageAttachment> storeAttachments(
            UUID chatId,
            Message message,
            List<MultipartFile> files
    ) {
        if (files == null || files.isEmpty()) {
            return List.of();
        }

        List<String> storedKeys = new ArrayList<>();
        List<MessageAttachment> attachments = new ArrayList<>();
        try {
            for (MultipartFile file : files) {
                if (file == null || file.isEmpty()) {
                    continue;
                }
                FileStorage.StoredFile stored = fileStorage.store(
                        "chat-attachments/" + chatId,
                        file.getOriginalFilename(),
                        file.getContentType(),
                        file.getBytes()
                );
                storedKeys.add(stored.key());

                MessageAttachment attachment = new MessageAttachment();
                attachment.setMessage(message);
                attachment.setFileKey(stored.key());
                attachment.setFileName(stored.originalFilename());
                attachment.setContentType(stored.contentType());
                attachment.setSizeBytes(stored.sizeBytes());
                attachments.add(attachment);
            }
        } catch (IOException exception) {
            cleanupFiles(storedKeys);
            throw new BadRequestException("FILE_READ_ERROR", "Не удалось прочитать файл");
        } catch (RuntimeException exception) {
            cleanupFiles(storedKeys);
            throw exception;
        }

        if (attachments.isEmpty()) {
            throw new BadRequestException("FILE_EMPTY", "Файл пустой");
        }
        FileCleanup.deleteIfNotCommitted(fileStorage, storedKeys);
        return attachments;
    }

    private void cleanupFiles(List<String> keys) {
        keys.forEach(fileStorage::delete);
    }

    private void deleteFilesAfterCommit(List<String> keys) {
        FileCleanup.deleteAfterCommit(fileStorage, keys);
    }

    private void touchLastRead(UUID chatId, UUID userId) {
        chatMemberRepository.findByChatIdAndUserId(chatId, userId)
                .ifPresent(member -> member.setLastReadAt(Instant.now()));
    }

    private Message requireMessage(UUID chatId, UUID messageId) {
        if (messageId == null) {
            throw new NotFoundException("MESSAGE_NOT_FOUND", "Сообщение не найдено");
        }
        return messageRepository.findByIdAndChatId(messageId, chatId)
                .orElseThrow(() -> new NotFoundException(
                        "MESSAGE_NOT_FOUND",
                        "Сообщение не найдено"
                ));
    }

    private void requireMessageAuthor(User actor, Message message, String messageText) {
        if (!actor.isAdmin() && !message.getSender().getId().equals(actor.getId())) {
            throw new ForbiddenException("ACCESS_DENIED", messageText);
        }
    }

    private ChatResponse createPrivate(UUID actorId, CreateChatRequest request) {
        User actor = accessService.requireActiveUser(actorId);
        UUID peerId = ValidationUtils.requireField(request.peerUserId(), "ID собеседника");
        if (peerId.equals(actorId)) {
            throw new BadRequestException(
                    "VALIDATION_ERROR",
                    "Нельзя создать личный чат с самим собой"
            );
        }
        User peer = requireParticipant(peerId);

        String directKey = directKey(actorId, peerId);
        Optional<ChatRoom> existing = chatRoomRepository.findByDirectKey(directKey);
        if (existing.isPresent()) {
            ChatRoom chat = existing.get();
            return ChatResponse.from(chat, chatMemberRepository.findByChatId(chat.getId()));
        }

                        UUID chatId = UUID.randomUUID();
        int inserted = chatRoomRepository.insertPrivateChatIfAbsent(
                chatId,
                actorId,
                directKey,
                Instant.now()
        );

        if (inserted == 0) {
            ChatRoom concurrent = chatRoomRepository.findByDirectKey(directKey)
                    .orElseThrow(() -> new ConflictException(
                            "PRIVATE_CHAT_CONFLICT",
                            "Не удалось создать личный чат, повторите попытку"
                    ));
            return ChatResponse.from(
                    concurrent,
                    chatMemberRepository.findByChatId(concurrent.getId())
            );
        }

        ChatRoom chat = chatRoomRepository.findById(chatId)
                .orElseThrow(() -> new IllegalStateException(
                        "Созданный личный чат не найден: " + chatId
                ));

        List<ChatMember> members = List.of(
                member(chat, actor),
                member(chat, peer)
        );
        chatMemberRepository.saveAll(members);
        return ChatResponse.from(chat, members);
    }

    private ChatResponse createGroup(UUID actorId, CreateChatRequest request) {
        User actor;
        Concert concert;
        if (request.concertId() == null) {
            actor = accessService.requirePlatformManagerOrAdmin(actorId);
            concert = null;
        } else {
            accessService.requireManagerOfConcert(actorId, request.concertId());
            actor = accessService.requireActiveUser(actorId);
            concert = accessService.requireConcert(request.concertId());
        }

        ChatRoom chat = new ChatRoom();
        chat.setType(ChatType.GROUP);
        chat.setTitle(ValidationUtils.requireText(
                request.title(),
                "Название",
                MAX_TITLE_LENGTH
        ));
        chat.setDescription(ValidationUtils.optionalText(
                request.description(),
                "Описание",
                MAX_DESCRIPTION_LENGTH
        ));
        chat.setConcert(concert);
        chat.setCreatedBy(actor);
        chatRoomRepository.save(chat);

        List<User> participants = resolveParticipants(actor, request.participantIds());
        List<ChatMember> members = participants.stream()
                .map(user -> member(chat, user))
                .toList();
        chatMemberRepository.saveAll(members);

        return ChatResponse.from(chat, members);
    }

    private void replaceMembers(ChatRoom chat, User actor, List<UUID> participantIds) {
        boolean includeActor = shouldIncludeActorOnUpdate(chat, actor);
        Map<UUID, User> desired = resolveParticipants(includeActor ? actor : null, participantIds)
                .stream()
                .collect(Collectors.toMap(
                        User::getId,
                        user -> user,
                        (first, second) -> first,
                        LinkedHashMap::new
                ));

        List<ChatMember> existing = chatMemberRepository.findByChatId(chat.getId());
        List<ChatMember> removed = existing.stream()
                .filter(member -> !desired.containsKey(member.getUser().getId()))
                .toList();
        if (!removed.isEmpty()) {
            chatMemberRepository.deleteAll(removed);
            removed.forEach(member -> presenceService.removedFromChat(
                    member.getUser().getId(), chat.getId()
            ));
        }

        Set<UUID> existingUserIds = existing.stream()
                .map(member -> member.getUser().getId())
                .collect(Collectors.toSet());

        List<ChatMember> added = desired.values().stream()
                .filter(user -> !existingUserIds.contains(user.getId()))
                .map(user -> member(chat, user))
                .toList();
        if (!added.isEmpty()) {
            chatMemberRepository.saveAll(added);
        }
    }

    private boolean shouldIncludeActorOnUpdate(ChatRoom chat, User actor) {
        if (!actor.isAdmin()) {
            return true;
        }
        if (chat.getCreatedBy() != null && chat.getCreatedBy().getId().equals(actor.getId())) {
            return true;
        }
        return chatMemberRepository.existsByChatIdAndUserId(chat.getId(), actor.getId());
    }

    private List<User> resolveParticipants(User actor, List<UUID> participantIds) {
        Map<UUID, User> participants = new LinkedHashMap<>();
        if (actor != null) {
            participants.put(actor.getId(), actor);
        }

        if (participantIds != null) {
            for (UUID participantId : participantIds) {
                UUID safeId = ValidationUtils.requireField(participantId, "ID участника");
                if (!participants.containsKey(safeId)) {
                    participants.put(safeId, requireParticipant(safeId));
                }
            }
        }
        return new ArrayList<>(participants.values());
    }

    private User requireParticipant(UUID userId) {
        User user = accessService.requireUser(userId);
        if (user.isBlocked()) {
            throw new ConflictException(
                    "USER_BLOCKED",
                    "Нельзя добавить в чат заблокированного сотрудника"
            );
        }
        return user;
    }

    private ChatMember member(ChatRoom chat, User user) {
        ChatMember member = new ChatMember();
        member.setChat(chat);
        member.setUser(user);
        return member;
    }

    private PageResponse<ChatResponse> toResponses(Page<ChatRoom> chats, UUID viewerId) {
        return PageResponse.from(chats, responseMapper(chats.getContent(), viewerId));
    }

    private List<ChatResponse> toResponseList(List<ChatRoom> chats, UUID viewerId) {
        Function<ChatRoom, ChatResponse> mapper = responseMapper(chats, viewerId);
        return chats.stream().map(mapper).toList();
    }

    private Function<ChatRoom, ChatResponse> responseMapper(List<ChatRoom> chats, UUID viewerId) {
        if (chats.isEmpty()) {
            return chat -> ChatResponse.from(chat, List.of(), null, 0L);
        }

        List<UUID> chatIds = chats.stream().map(ChatRoom::getId).toList();
        Map<UUID, List<ChatMember>> membersByChat = chatMemberRepository.findByChatIdIn(chatIds)
                .stream()
                .collect(Collectors.groupingBy(member -> member.getChat().getId()));
        Map<UUID, MessageResponse> lastMessages = lastMessages(chatIds);
        Map<UUID, Long> unreadCounts = unreadCounts(chatIds, viewerId);

        return chat -> ChatResponse.from(
                chat,
                membersByChat.getOrDefault(chat.getId(), List.of()),
                lastMessages.get(chat.getId()),
                unreadCounts.getOrDefault(chat.getId(), 0L)
        );
    }

    private Map<UUID, MessageResponse> lastMessages(List<UUID> chatIds) {
        List<UUID> messageIds = messageRepository.findLastMessageIds(chatIds);
        if (messageIds.isEmpty()) {
            return Map.of();
        }

        List<Message> messages = messageRepository.findAllByIdIn(messageIds);
        Map<UUID, List<MessageAttachment>> attachmentsByMessage = attachmentsByMessage(
                messages.stream().map(Message::getId).toList()
        );

        Map<UUID, MessageResponse> result = new HashMap<>();
        for (Message message : messages) {
            result.put(
                    message.getChat().getId(),
                    MessageResponse.from(
                            message,
                            attachmentsByMessage.getOrDefault(message.getId(), List.of())
                    )
            );
        }
        return result;
    }

    private Map<UUID, Long> unreadCounts(List<UUID> chatIds, UUID viewerId) {
        if (viewerId == null) {
            return Map.of();
        }
        return messageRepository.countUnreadByChatIds(chatIds, viewerId)
                .stream()
                .collect(Collectors.toMap(
                        MessageRepository.UnreadCount::getChatId,
                        MessageRepository.UnreadCount::getUnreadCount
                ));
    }

    private Map<UUID, List<MessageAttachment>> attachmentsByMessage(List<UUID> messageIds) {
        if (messageIds.isEmpty()) {
            return Map.of();
        }
        return attachmentRepository
                .findByMessageIdInOrderByCreatedAtAscIdAsc(messageIds)
                .stream()
                .collect(Collectors.groupingBy(
                        attachment -> attachment.getMessage().getId()
                ));
    }

    private MessagePageResponse messagePage(UUID chatId, int page, int size) {
        return toMessagePage(
                messageRepository.findByChatIdOrderByCreatedAtDescIdDesc(
                        chatId,
                        ValidationUtils.pageRequest(page, size)
                )
        );
    }

    private MessagePageResponse toMessagePage(Page<Message> messages) {
        Map<UUID, List<MessageAttachment>> attachmentsByMessage = attachmentsByMessage(
                messages.getContent().stream().map(Message::getId).toList()
        );

        return new MessagePageResponse(
                messages.getContent().stream()
                        .map(message -> MessageResponse.from(
                                message,
                                attachmentsByMessage.getOrDefault(message.getId(), List.of())
                        ))
                        .toList(),
                messages.getNumber(),
                messages.getSize(),
                messages.getTotalElements(),
                messages.getTotalPages(),
                messages.hasNext(),
                messages.hasPrevious()
        );
    }

    private String searchPattern(String query) {
        String normalized = ValidationUtils.requireText(query, "Поисковый запрос", MAX_SEARCH_LENGTH)
                .toLowerCase(Locale.ROOT);
        return "%" + normalized
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_") + "%";
    }

    private String directKey(UUID first, UUID second) {
        return first.compareTo(second) <= 0
                ? first + ":" + second
                : second + ":" + first;
    }
}
