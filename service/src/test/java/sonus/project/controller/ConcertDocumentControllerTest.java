package sonus.project.controller;

import sonus.project.dto.document.ConcertDocumentResponse;
import sonus.project.dto.document.CreateTableDocumentRequest;
import sonus.project.dto.document.UpdateDocumentRequest;
import sonus.project.entity.User;
import sonus.project.exception.GlobalExceptionHandler;
import sonus.project.repository.UserRepository;
import sonus.project.security.CurrentUserService;
import sonus.project.security.JwtService;
import sonus.project.security.RestAccessDeniedHandler;
import sonus.project.security.RestAuthenticationEntryPoint;
import sonus.project.security.SecurityConfig;
import sonus.project.security.SecurityProblemWriter;
import sonus.project.service.ConcertDocumentService;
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
import static org.mockito.ArgumentMatchers.eq;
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

@WebMvcTest({ConcertDocumentController.class, ManagerConcertDocumentController.class})
@Import({
        SecurityConfig.class,
        CurrentUserService.class,
        SecurityProblemWriter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class ConcertDocumentControllerTest {

    private static final String AUTHORIZATION = "Bearer test-token";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private ConcertDocumentService documentService;

    @Test
    void documentEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/concerts/{id}/documents", UUID.randomUUID()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void userListsDocuments() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        when(documentService.list(userId, concertId)).thenReturn(List.of(response(concertId)));

        mockMvc.perform(get("/api/v1/concerts/{id}/documents", concertId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].kind").value("TABLE"))
                .andExpect(jsonPath("$[0].title").value("Контакты"));
    }

    @Test
    void managerCreatesTableDocument() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        when(documentService.createTable(eq(userId), eq(concertId), any())).thenReturn(response(concertId));

        mockMvc.perform(post("/api/v1/manager/concerts/{id}/documents/table", concertId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Контакты\",\"content\":\"Иван\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.kind").value("TABLE"));

        verify(documentService).createTable(eq(userId), eq(concertId), any(CreateTableDocumentRequest.class));
    }

    @Test
    void managerCreatesFileDocument() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        when(documentService.createFile(eq(userId), eq(concertId), eq("План"), eq(null), eq(null), any()))
                .thenReturn(response(concertId));
        MockMultipartFile file = new MockMultipartFile(
                "file", "plan.pdf", "application/pdf", "data".getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/v1/manager/concerts/{id}/documents/file", concertId)
                        .file(file)
                        .param("title", "План")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isCreated());

        verify(documentService).createFile(eq(userId), eq(concertId), eq("План"), eq(null), eq(null), any());
    }

    @Test
    void missingFilePartReturnsFileRequired() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();

        mockMvc.perform(multipart("/api/v1/manager/concerts/{id}/documents/file", concertId)
                        .param("title", "План")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FILE_REQUIRED"));
    }

    @Test
    void managerUpdatesDocument() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        UUID documentId = UUID.randomUUID();
        when(documentService.update(eq(userId), eq(concertId), eq(documentId), any()))
                .thenReturn(response(concertId));

        mockMvc.perform(put("/api/v1/manager/concerts/{id}/documents/{docId}", concertId, documentId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Контакты\",\"content\":\"Иван\"}"))
                .andExpect(status().isOk());

        verify(documentService).update(eq(userId), eq(concertId), eq(documentId), any(UpdateDocumentRequest.class));
    }

    @Test
    void managerReplacesFileViaMultipartPut() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        UUID documentId = UUID.randomUUID();
        when(documentService.replaceFile(eq(userId), eq(concertId), eq(documentId), any()))
                .thenReturn(response(concertId));
        MockMultipartFile file = new MockMultipartFile(
                "file", "new.pdf", "application/pdf", "data".getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/v1/manager/concerts/{id}/documents/{docId}/file",
                        concertId, documentId)
                        .file(file)
                        .with(request -> {
                            request.setMethod("PUT");
                            return request;
                        })
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk());
    }

    @Test
    void managerDeletesDocument() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        UUID documentId = UUID.randomUUID();

        mockMvc.perform(delete("/api/v1/manager/concerts/{id}/documents/{docId}", concertId, documentId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isNoContent());

        verify(documentService).delete(userId, concertId, documentId);
    }

    @Test
    void userDownloadsFileWithAttachmentHeaders() throws Exception {
        UUID userId = authenticate();
        UUID concertId = UUID.randomUUID();
        UUID documentId = UUID.randomUUID();
        when(documentService.download(userId, concertId, documentId)).thenReturn(new DownloadedFile(
                new ByteArrayResource("pdf-bytes".getBytes(StandardCharsets.UTF_8)),
                "plan.pdf",
                "application/pdf",
                9L
        ));

        mockMvc.perform(get("/api/v1/concerts/{id}/documents/{docId}/file", concertId, documentId)
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(content().bytes("pdf-bytes".getBytes(StandardCharsets.UTF_8)))
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "application/pdf"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.containsString("plan.pdf")));
    }

    private UUID authenticate() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        ReflectionTestUtils.setField(user, "id", userId);
        user.setEmail("test@example.com");
        user.setFirstName("Ivan");
        user.setLastName("Petrov");

        when(jwtService.parseAccessToken("test-token")).thenReturn(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        return userId;
    }

    private ConcertDocumentResponse response(UUID concertId) {
        return new ConcertDocumentResponse(
                UUID.randomUUID(),
                concertId,
                "TABLE",
                "Контакты",
                null,
                "Иван",
                null,
                null,
                null,
                null,
                0,
                Instant.now(),
                Instant.now()
        );
    }
}
