package sonus.project.controller;

import sonus.project.dto.chat.ChatResponse;
import sonus.project.dto.chat.CreateChatRequest;
import sonus.project.dto.chat.MessagePageResponse;
import sonus.project.dto.chat.MessageResponse;
import sonus.project.dto.chat.SendMessageRequest;
import sonus.project.dto.chat.TypingRequest;
import sonus.project.dto.chat.UpdateMessageRequest;
import sonus.project.dto.chat.UserPresenceResponse;
import sonus.project.dto.common.PageResponse;
import sonus.project.dto.user.UserSummaryResponse;
import sonus.project.entity.ChatType;
import sonus.project.entity.User;
import sonus.project.exception.GlobalExceptionHandler;
import sonus.project.repository.UserRepository;
import sonus.project.security.CurrentUserService;
import sonus.project.security.JwtService;
import sonus.project.security.RestAccessDeniedHandler;
import sonus.project.security.RestAuthenticationEntryPoint;
import sonus.project.security.SecurityConfig;
import sonus.project.security.SecurityProblemWriter;
import sonus.project.service.ChatService;
import sonus.project.service.DownloadedFile;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({ChatController.class, AdminChatController.class})
@Import({
        SecurityConfig.class,
        CurrentUserService.class,
        SecurityProblemWriter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class ChatControllersTest {

    private static final String AUTHORIZATION = "Bearer test-token";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private ChatService chatService;

    @Test
    void chatEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/chats"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void userListsOwnChats() throws Exception {
        UUID userId = authenticate(false);
        ChatResponse response = chatResponse();
        when(chatService.listMine(userId, 1, 10)).thenReturn(chatPage(response, 1, 10));

        mockMvc.perform(get("/api/v1/chats")
                        .param("page", "1")
                        .param("size", "10")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("Group"))
                .andExpect(jsonPath("$.items[0].type").value("GROUP"))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(11))
                .andExpect(jsonPath("$.hasNext").value(true));

        verify(chatService).listMine(userId, 1, 10);
    }

    @Test
    void userSearchesOwnChats() throws Exception {
        UUID userId = authenticate(false);
        when(chatService.searchMine(userId, "Group", 1, 10))
                .thenReturn(chatPage(chatResponse(), 1, 10));

        mockMvc.perform(get("/api/v1/chats/search")
                        .param("query", "Group")
                        .param("page", "1")
                        .param("size", "10")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("Group"))
                .andExpect(jsonPath("$.page").value(1));

        verify(chatService).searchMine(userId, "Group", 1, 10);
    }

    @Test
    void userSearchesMessagesAcrossOwnChatsWithoutChatId() throws Exception {
        UUID userId = authenticate(false);
        when(chatService.searchMessages(userId, "Hello", null, 1, 10))
                .thenReturn(messagePage(UUID.randomUUID()));

        mockMvc.perform(get("/api/v1/chats/messages/search")
                        .param("query", "Hello")
                        .param("page", "1")
                        .param("size", "10")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].text").value("Hello"))
                .andExpect(jsonPath("$.page").value(2));

        verify(chatService).searchMessages(eq(userId), eq("Hello"), isNull(), eq(1), eq(10));
    }

    @Test
    void userSearchesMessagesInsideOwnChat() throws Exception {
        UUID userId = authenticate(false);
        UUID chatId = UUID.randomUUID();
        when(chatService.searchMessages(userId, "Hello", chatId, 0, 50))
                .thenReturn(messagePage(chatId));

        mockMvc.perform(get("/api/v1/chats/messages/search")
                        .param("query", "Hello")
                        .param("chatId", chatId.toString())
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].chatId").value(chatId.toString()));

        verify(chatService).searchMessages(userId, "Hello", chatId, 0, 50);
    }

    @Test
    void userCreatesPrivateChatForCurrentUser() throws Exception {
        UUID userId = authenticate(false);
        UUID peerId = UUID.randomUUID();
        ChatResponse response = chatResponse();
        when(chatService.create(eq(userId), any(CreateChatRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/chats")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "PRIVATE",
                                  "peerUserId": "%s"
                                }
                                """.formatted(peerId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Group"));

        verify(chatService).create(eq(userId), any(CreateChatRequest.class));
    }

    @Test
    void userReadsMessageHistoryWithPaging() throws Exception {
        UUID userId = authenticate(false);
        UUID chatId = UUID.randomUUID();
        when(chatService.listMessages(userId, chatId, 2, 10))
                .thenReturn(messagePage(chatId));

        mockMvc.perform(get("/api/v1/chats/{chatId}/messages", chatId)
                        .param("page", "2")
                        .param("size", "10")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].text").value("Hello"))
                .andExpect(jsonPath("$.page").value(2));

        verify(chatService).listMessages(userId, chatId, 2, 10);
    }

    @Test
    void userSendsMessageForCurrentUser() throws Exception {
        UUID userId = authenticate(false);
        UUID chatId = UUID.randomUUID();
        when(chatService.sendMessage(eq(userId), eq(chatId), any(SendMessageRequest.class)))
                .thenReturn(messageResponse(chatId));

        mockMvc.perform(post("/api/v1/chats/{chatId}/messages", chatId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"text": "Hello"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.text").value("Hello"))
                .andExpect(jsonPath("$.chatId").value(chatId.toString()));

        verify(chatService).sendMessage(eq(userId), eq(chatId), any(SendMessageRequest.class));
    }

    @Test
    void nonAdminCannotAccessAdminChats() throws Exception {
        authenticate(false);

        mockMvc.perform(get("/api/v1/admin/chats")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        verify(chatService, never()).listAll(any(), anyInt(), anyInt());

        mockMvc.perform(get("/api/v1/admin/chats/search")
                        .param("query", "Group")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(get("/api/v1/admin/chats/messages/search")
                        .param("query", "Hello")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        verify(chatService, never()).searchAll(any(), anyString(), anyInt(), anyInt());
        verify(chatService, never()).searchMessagesAsAdmin(
                any(), anyString(), any(), anyInt(), anyInt()
        );
    }

    @Test
    void adminListsAllChats() throws Exception {
        UUID userId = authenticate(true);
        when(chatService.listAll(userId, 0, 50)).thenReturn(chatPage(chatResponse(), 0, 50));

        mockMvc.perform(get("/api/v1/admin/chats")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("Group"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(50));

        verify(chatService).listAll(userId, 0, 50);
    }

    @Test
    void adminSearchesAllChats() throws Exception {
        UUID userId = authenticate(true);
        when(chatService.searchAll(userId, "Group", 0, 50))
                .thenReturn(chatPage(chatResponse(), 0, 50));

        mockMvc.perform(get("/api/v1/admin/chats/search")
                        .param("query", "Group")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("Group"));

        verify(chatService).searchAll(userId, "Group", 0, 50);
    }

    @Test
    void adminSearchesMessagesInAnyChat() throws Exception {
        UUID userId = authenticate(true);
        UUID chatId = UUID.randomUUID();
        when(chatService.searchMessagesAsAdmin(userId, "Hello", chatId, 0, 50))
                .thenReturn(messagePage(chatId));

        mockMvc.perform(get("/api/v1/admin/chats/messages/search")
                        .param("query", "Hello")
                        .param("chatId", chatId.toString())
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].chatId").value(chatId.toString()));

        verify(chatService).searchMessagesAsAdmin(userId, "Hello", chatId, 0, 50);
    }

    @Test
    void adminReadsAnyChatMessages() throws Exception {
        UUID userId = authenticate(true);
        UUID chatId = UUID.randomUUID();
        when(chatService.listMessagesAsAdmin(userId, chatId, 0, 20))
                .thenReturn(messagePage(chatId));

        mockMvc.perform(get("/api/v1/admin/chats/{chatId}/messages", chatId)
                        .param("size", "20")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].text").value("Hello"));

        verify(chatService).listMessagesAsAdmin(userId, chatId, 0, 20);
    }

    @Test
    void userMarksChatRead() throws Exception {
        UUID userId = authenticate(false);
        UUID chatId = UUID.randomUUID();
        when(chatService.markRead(userId, chatId)).thenReturn(chatResponse());

        mockMvc.perform(post("/api/v1/chats/{chatId}/read", chatId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Group"));

        verify(chatService).markRead(userId, chatId);
    }

    @Test
    void userSetsTypingForCurrentUser() throws Exception {
        UUID userId = authenticate(false);
        UUID chatId = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/chats/{chatId}/typing", chatId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"typing\":true}")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isNoContent());

        verify(chatService).setTyping(eq(userId), eq(chatId), any(TypingRequest.class));
    }

    @Test
    void userReadsChatPresence() throws Exception {
        UUID userId = authenticate(false);
        UUID chatId = UUID.randomUUID();
        when(chatService.listPresence(userId, chatId)).thenReturn(List.of(
                new UserPresenceResponse(userId, true, null)
        ));

        mockMvc.perform(get("/api/v1/chats/{chatId}/presence", chatId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value(userId.toString()))
                .andExpect(jsonPath("$[0].online").value(true));

        verify(chatService).listPresence(userId, chatId);
    }

    @Test
    void userEditsOwnMessage() throws Exception {
        UUID userId = authenticate(false);
        UUID chatId = UUID.randomUUID();
        UUID messageId = UUID.randomUUID();
        when(chatService.editMessage(
                eq(userId),
                eq(chatId),
                eq(messageId),
                any(UpdateMessageRequest.class)
        )).thenReturn(messageResponse(chatId));

        mockMvc.perform(put("/api/v1/chats/{chatId}/messages/{messageId}", chatId, messageId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"text": "Edited"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.text").value("Hello"));

        verify(chatService).editMessage(
                eq(userId),
                eq(chatId),
                eq(messageId),
                any(UpdateMessageRequest.class)
        );
    }

    @Test
    void userDeletesOwnMessage() throws Exception {
        UUID userId = authenticate(false);
        UUID chatId = UUID.randomUUID();
        UUID messageId = UUID.randomUUID();

        mockMvc.perform(delete("/api/v1/chats/{chatId}/messages/{messageId}", chatId, messageId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isNoContent());

        verify(chatService).deleteMessage(userId, chatId, messageId);
    }

    @Test
    void userSendsMessageWithAttachments() throws Exception {
        UUID userId = authenticate(false);
        UUID chatId = UUID.randomUUID();
        MockMultipartFile file = new MockMultipartFile(
                "files",
                "hello.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "Hello".getBytes(StandardCharsets.UTF_8)
        );
        when(chatService.sendMessageWithAttachments(
                eq(userId),
                eq(chatId),
                eq("Text"),
                anyList()
        )).thenReturn(messageResponse(chatId));

        mockMvc.perform(multipart("/api/v1/chats/{chatId}/messages/attachments", chatId)
                        .file(file)
                        .param("text", "Text")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.text").value("Hello"));

        verify(chatService).sendMessageWithAttachments(
                eq(userId),
                eq(chatId),
                eq("Text"),
                anyList()
        );
    }

    @Test
    void userDownloadsAttachment() throws Exception {
        UUID userId = authenticate(false);
        UUID chatId = UUID.randomUUID();
        UUID attachmentId = UUID.randomUUID();
        byte[] content = "file-content".getBytes(StandardCharsets.UTF_8);
        when(chatService.downloadAttachment(userId, chatId, attachmentId))
                .thenReturn(new DownloadedFile(
                        new ByteArrayResource(content),
                        "hello.txt",
                        MediaType.TEXT_PLAIN_VALUE,
                        content.length
                ));

        mockMvc.perform(get(
                        "/api/v1/chats/{chatId}/attachments/{attachmentId}",
                        chatId,
                        attachmentId
                ).header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(header().exists(HttpHeaders.CONTENT_DISPOSITION))
                .andExpect(content().contentType(MediaType.TEXT_PLAIN))
                .andExpect(content().bytes(content));

        verify(chatService).downloadAttachment(userId, chatId, attachmentId);
    }

    private UUID authenticate(boolean admin) {
        UUID userId = UUID.randomUUID();
        User user = new User();
        ReflectionTestUtils.setField(user, "id", userId);
        user.setEmail("test@example.com");
        user.setFirstName("Ivan");
        user.setLastName("Petrov");
        user.setAdmin(admin);

        when(jwtService.parseAccessToken("test-token")).thenReturn(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        return userId;
    }

    private ChatResponse chatResponse() {
        UUID creatorId = UUID.randomUUID();
        return new ChatResponse(
                UUID.randomUUID(),
                ChatType.GROUP,
                "Group",
                "Description",
                null,
                new UserSummaryResponse(creatorId, "creator@example.com", "Ivan", "Petrov", null),
                List.of(new UserSummaryResponse(creatorId, "creator@example.com", "Ivan", "Petrov", null)),
                Instant.parse("2026-11-06T10:00:00Z"),
                Instant.parse("2026-11-06T10:00:00Z"),
                null,
                0
        );
    }

    private PageResponse<ChatResponse> chatPage(ChatResponse response, int page, int size) {
        return new PageResponse<>(
                List.of(response),
                page,
                size,
                size + 1L,
                2,
                true,
                page > 0
        );
    }

    private MessagePageResponse messagePage(UUID chatId) {
        return new MessagePageResponse(
                List.of(messageResponse(chatId)),
                2,
                10,
                1,
                1,
                false,
                true
        );
    }

    private MessageResponse messageResponse(UUID chatId) {
        UUID senderId = UUID.randomUUID();
        return new MessageResponse(
                UUID.randomUUID(),
                chatId,
                new UserSummaryResponse(senderId, "sender@example.com", "Ivan", "Petrov", null),
                "Hello",
                List.of(),
                null,
                Instant.parse("2026-11-06T10:00:00Z"),
                Instant.parse("2026-11-06T10:00:00Z")
        );
    }
}
