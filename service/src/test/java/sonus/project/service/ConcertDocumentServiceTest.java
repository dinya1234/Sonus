package sonus.project.service;

import sonus.project.dto.document.ConcertDocumentResponse;
import sonus.project.dto.document.CreateTableDocumentRequest;
import sonus.project.dto.document.UpdateDocumentRequest;
import sonus.project.entity.Concert;
import sonus.project.entity.ConcertDocument;
import sonus.project.entity.ConcertDocumentKind;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.User;
import sonus.project.exception.BadRequestException;
import sonus.project.exception.ForbiddenException;
import sonus.project.exception.NotFoundException;
import sonus.project.repository.ConcertDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConcertDocumentServiceTest {

    @Mock
    private ConcertDocumentRepository documentRepository;

    @Mock
    private ConcertAccessService accessService;

    @Mock
    private FileStorage fileStorage;

    private ConcertDocumentService service;

    private final UUID actorId = UUID.randomUUID();
    private final UUID concertId = UUID.randomUUID();
    private final User author = user(UUID.randomUUID());
    private final Concert concert = concert(concertId);

    @BeforeEach
    void setUp() {
        service = new ConcertDocumentService(documentRepository, accessService, fileStorage);
    }

    @Test
    void tableDocumentIsCreatedWithAuthorAndWithoutFileFields() {
        allowManager();
        when(accessService.requireConcert(concertId)).thenReturn(concert);
        when(documentRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ConcertDocumentResponse response = service.createTable(actorId, concertId,
                new CreateTableDocumentRequest("Контакты", "Телефоны", "Иван, +7999", 3));

        ArgumentCaptor<ConcertDocument> captor = ArgumentCaptor.forClass(ConcertDocument.class);
        verify(documentRepository).save(captor.capture());
        ConcertDocument saved = captor.getValue();
        assertThat(saved.getKind()).isEqualTo(ConcertDocumentKind.TABLE);
        assertThat(saved.getTitle()).isEqualTo("Контакты");
        assertThat(saved.getContent()).isEqualTo("Иван, +7999");
        assertThat(saved.getSortOrder()).isEqualTo(3);
        assertThat(saved.getConcert()).isSameAs(concert);
        assertThat(saved.getCreatedBy()).isSameAs(author);
        assertThat(saved.getFileKey()).isNull();
        assertThat(response.kind()).isEqualTo("TABLE");
        assertThat(response.url()).isNull();
    }

    @Test
    void outsiderIsRejectedBeforeConcertOrDocumentLookup() {
        doThrow(new ForbiddenException("NOT_ASSIGNED", "Нет доступа"))
                .when(accessService).requireAccess(actorId, concertId);

        assertThatThrownBy(() -> service.list(actorId, concertId))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("NOT_ASSIGNED"));

        verify(accessService, never()).requireConcert(any());
        verifyNoInteractions(documentRepository);
    }

    @Test
    void nonManagerCannotCreateDocument() {
        doThrow(new ForbiddenException("ACCESS_DENIED", "Недостаточно прав"))
                .when(accessService).requireAnyRoleUser(actorId, concertId, ConcertRole.MANAGER);

        assertThatThrownBy(() -> service.createTable(actorId, concertId,
                new CreateTableDocumentRequest("Title", null, "content", 0)))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("ACCESS_DENIED"));
        verify(accessService, never()).requireConcert(any());
        verifyNoInteractions(documentRepository);
    }

    @Test
    void tableContentIsRequiredAndLengthLimited() {
        allowManager();
        when(accessService.requireConcert(concertId)).thenReturn(concert);

        assertThatThrownBy(() -> service.createTable(actorId, concertId,
                new CreateTableDocumentRequest("Title", null, "  ", 0)))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.createTable(actorId, concertId,
                new CreateTableDocumentRequest("Title", null, "x".repeat(20001), 0)))
                .isInstanceOf(BadRequestException.class);
        verify(documentRepository, never()).save(any());
    }

    @Test
    void sortOrderCannotBeNegative() {
        allowManager();
        when(accessService.requireConcert(concertId)).thenReturn(concert);

        assertThatThrownBy(() -> service.createTable(actorId, concertId,
                new CreateTableDocumentRequest("Title", null, "content", -1)))
                .isInstanceOfSatisfying(BadRequestException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("VALIDATION_ERROR"));
        verify(documentRepository, never()).save(any());
    }

    @Test
    void fileDocumentStoresFileAndNeverReturnsItsKey() {
        allowManager();
        when(accessService.requireConcert(concertId)).thenReturn(concert);
        when(fileStorage.store(eq("concert-documents/" + concertId), any(), any(), any()))
                .thenReturn(new FileStorage.StoredFile(
                        "concert-documents/" + concertId + "/stored-key",
                        "план.csv",
                        "text/csv",
                        7L
                ));
        when(documentRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ConcertDocumentResponse response = service.createFile(
                actorId,
                concertId,
                "План",
                null,
                null,
                new MockMultipartFile("file", "план.csv", "text/csv", "a,b,c".getBytes())
        );

        ArgumentCaptor<ConcertDocument> captor = ArgumentCaptor.forClass(ConcertDocument.class);
        verify(documentRepository).save(captor.capture());
        ConcertDocument saved = captor.getValue();
        assertThat(saved.getKind()).isEqualTo(ConcertDocumentKind.FILE);
        assertThat(saved.getFileKey()).isEqualTo("concert-documents/" + concertId + "/stored-key");
        assertThat(saved.getFileName()).isEqualTo("план.csv");
        assertThat(saved.getSizeBytes()).isEqualTo(7L);
        assertThat(response.url())
                .isEqualTo("/api/v1/concerts/" + concertId + "/documents/" + saved.getId() + "/file");
        assertThat(response.toString()).doesNotContain("stored-key");
        verify(documentRepository).lockDocuments("concert-docs:" + concertId);
    }

    @Test
    void emptyFileIsRejectedBeforeStorage() {
        allowManager();
        when(accessService.requireConcert(concertId)).thenReturn(concert);

        assertThatThrownBy(() -> service.createFile(
                actorId, concertId, "План", null, null,
                new MockMultipartFile("file", "empty.pdf", "application/pdf", new byte[0])
        ))
                .isInstanceOfSatisfying(BadRequestException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("FILE_REQUIRED"));
        verifyNoInteractions(fileStorage);
        verify(documentRepository, never()).save(any());
    }

    @Test
    void updateTableReplacesContentAndMetadata() {
        allowManager();
        ConcertDocument document = document(ConcertDocumentKind.TABLE, "old");
        when(documentRepository.findByIdAndConcertId(document.getId(), concertId))
                .thenReturn(Optional.of(document));

        ConcertDocumentResponse response = service.update(
                actorId, concertId, document.getId(),
                new UpdateDocumentRequest("Новый заголовок", "Описание", "new content", 5)
        );

        assertThat(document.getTitle()).isEqualTo("Новый заголовок");
        assertThat(document.getDescription()).isEqualTo("Описание");
        assertThat(document.getContent()).isEqualTo("new content");
        assertThat(document.getSortOrder()).isEqualTo(5);
        assertThat(response.content()).isEqualTo("new content");
    }

    @Test
    void tableContentCannotBeSetOnFileDocument() {
        allowManager();
        ConcertDocument document = document(ConcertDocumentKind.FILE, null);
        when(documentRepository.findByIdAndConcertId(document.getId(), concertId))
                .thenReturn(Optional.of(document));

        assertThatThrownBy(() -> service.update(
                actorId, concertId, document.getId(),
                new UpdateDocumentRequest("Title", null, "content", 0)
        ))
                .isInstanceOfSatisfying(BadRequestException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("VALIDATION_ERROR"));
        assertThat(document.getTitle()).isEqualTo("Файл");
    }

    @Test
    void replacingFileRemovesPreviousFile() {
        allowManager();
        ConcertDocument document = document(ConcertDocumentKind.FILE, null);
        document.setFileKey("old-key");
        when(documentRepository.findByIdAndConcertId(document.getId(), concertId))
                .thenReturn(Optional.of(document));
        when(fileStorage.store(eq("concert-documents/" + concertId), any(), any(), any()))
                .thenReturn(new FileStorage.StoredFile(
                        "concert-documents/" + concertId + "/new-key",
                        "new.pdf",
                        "application/pdf",
                        4L
                ));

        ConcertDocumentResponse response = service.replaceFile(
                actorId, concertId, document.getId(),
                new MockMultipartFile("file", "new.pdf", "application/pdf", "data".getBytes())
        );

        assertThat(document.getFileKey()).isEqualTo("concert-documents/" + concertId + "/new-key");
        assertThat(document.getFileName()).isEqualTo("new.pdf");
        assertThat(response.fileName()).isEqualTo("new.pdf");
        verify(documentRepository).lockDocuments("concert-docs:" + concertId);
        verify(documentRepository).findForUpdateByIdAndConcertId(document.getId(), concertId);
        verify(fileStorage).delete("old-key");
    }

    @Test
    void deletingDocumentRemovesItsFile() {
        allowManager();
        ConcertDocument document = document(ConcertDocumentKind.FILE, null);
        document.setFileKey("old-key");
        when(documentRepository.findByIdAndConcertId(document.getId(), concertId))
                .thenReturn(Optional.of(document));

        service.delete(actorId, concertId, document.getId());

        verify(documentRepository).lockDocuments("concert-docs:" + concertId);
        verify(documentRepository).findForUpdateByIdAndConcertId(document.getId(), concertId);
        verify(documentRepository).delete(document);
        verify(fileStorage).delete("old-key");
    }

    @Test
    void downloadReturnsFileMetadata() {
        allowRead();
        ConcertDocument document = document(ConcertDocumentKind.FILE, null);
        document.setFileKey("file-key");
        document.setFileName("план.pdf");
        document.setContentType("application/pdf");
        document.setSizeBytes(12L);
        when(documentRepository.findByIdAndConcertId(document.getId(), concertId))
                .thenReturn(Optional.of(document));
        org.springframework.core.io.ByteArrayResource resource =
                new org.springframework.core.io.ByteArrayResource("data".getBytes());
        when(fileStorage.load("file-key")).thenReturn(resource);

        DownloadedFile file = service.download(actorId, concertId, document.getId());

        assertThat(file.resource()).isSameAs(resource);
        assertThat(file.fileName()).isEqualTo("план.pdf");
        assertThat(file.contentType()).isEqualTo("application/pdf");
        assertThat(file.sizeBytes()).isEqualTo(12L);
    }

    @Test
    void tableDocumentCannotBeDownloadedAsFile() {
        allowRead();
        ConcertDocument document = document(ConcertDocumentKind.TABLE, "content");
        when(documentRepository.findByIdAndConcertId(document.getId(), concertId))
                .thenReturn(Optional.of(document));

        assertThatThrownBy(() -> service.download(actorId, concertId, document.getId()))
                .isInstanceOfSatisfying(BadRequestException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("DOCUMENT_NOT_FILE"));
        verifyNoInteractions(fileStorage);
    }

    @Test
    void missingDocumentIsNotFound() {
        allowRead();
        UUID documentId = UUID.randomUUID();
        when(documentRepository.findByIdAndConcertId(documentId, concertId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(actorId, concertId, documentId))
                .isInstanceOfSatisfying(NotFoundException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("DOCUMENT_NOT_FOUND"));
    }

    private void allowManager() {
        when(accessService.requireAnyRoleUser(actorId, concertId, ConcertRole.MANAGER))
                .thenReturn(author);
    }

    private void allowRead() {
        org.mockito.Mockito.doNothing().when(accessService).requireAccess(actorId, concertId);
        when(accessService.requireConcert(concertId)).thenReturn(concert);
    }

    private User user(UUID id) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", id);
        user.setEmail("manager@example.com");
        user.setFirstName("Ivan");
        user.setLastName("Petrov");
        return user;
    }

    private Concert concert(UUID id) {
        Concert concert = new Concert();
        ReflectionTestUtils.setField(concert, "id", id);
        return concert;
    }

    private ConcertDocument document(ConcertDocumentKind kind, String content) {
        ConcertDocument document = new ConcertDocument();
        ReflectionTestUtils.setField(document, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(document, "createdAt", Instant.now());
        ReflectionTestUtils.setField(document, "updatedAt", Instant.now());
        document.setConcert(concert);
        document.setCreatedBy(author);
        document.setKind(kind);
        document.setTitle("Файл");
        document.setContent(content);
        document.setSortOrder(0);
        return document;
    }
}
