package sonus.project.service;

import sonus.project.common.validation.ValidationUtils;
import sonus.project.dto.document.ConcertDocumentResponse;
import sonus.project.dto.document.CreateTableDocumentRequest;
import sonus.project.dto.document.UpdateDocumentRequest;
import sonus.project.entity.Concert;
import sonus.project.entity.ConcertDocument;
import sonus.project.entity.ConcertDocumentKind;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.User;
import sonus.project.exception.BadRequestException;
import sonus.project.exception.NotFoundException;
import sonus.project.repository.ConcertDocumentRepository;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class ConcertDocumentService {

    private static final int MAX_TITLE_LENGTH = 255;
    private static final int MAX_DESCRIPTION_LENGTH = 1000;
    private static final int MAX_CONTENT_LENGTH = 20000;
    private static final long MAX_FILE_SIZE_BYTES = 25L * 1024 * 1024;

    private final ConcertDocumentRepository documentRepository;
    private final ConcertAccessService accessService;
    private final FileStorage fileStorage;

    public ConcertDocumentService(
            ConcertDocumentRepository documentRepository,
            ConcertAccessService accessService,
            FileStorage fileStorage
    ) {
        this.documentRepository = documentRepository;
        this.accessService = accessService;
        this.fileStorage = fileStorage;
    }

    @Transactional(readOnly = true)
    public List<ConcertDocumentResponse> list(UUID actorId, UUID concertId) {
        requireReadAccess(actorId, concertId);
        return documentRepository.findByConcertIdOrderBySortOrderAscIdAsc(concertId).stream()
                .map(ConcertDocumentResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ConcertDocumentResponse get(UUID actorId, UUID concertId, UUID documentId) {
        requireReadAccess(actorId, concertId);
        return ConcertDocumentResponse.from(requireDocument(concertId, documentId));
    }

    @Transactional(readOnly = true)
    public DownloadedFile download(UUID actorId, UUID concertId, UUID documentId) {
        ConcertDocument document = requireDocumentForRead(actorId, concertId, documentId);
        requireFile(document);
        return new DownloadedFile(
                fileStorage.load(document.getFileKey()),
                document.getFileName(),
                document.getContentType(),
                document.getSizeBytes() == null ? 0L : document.getSizeBytes()
        );
    }

    @Transactional
    public ConcertDocumentResponse createTable(
            UUID actorId,
            UUID concertId,
            CreateTableDocumentRequest request
    ) {
        User author = requireManager(actorId, concertId);
        Concert concert = accessService.requireConcert(concertId);

        CreateTableDocumentRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");
        DocumentValues values = validate(
                safeRequest.title(),
                safeRequest.description(),
                safeRequest.content(),
                safeRequest.sortOrder(),
                true
        );

        ConcertDocument document = new ConcertDocument();
        document.setConcert(concert);
        document.setCreatedBy(author);
        document.setKind(ConcertDocumentKind.TABLE);
        applyCommon(document, values);
        document.setContent(values.content());
        return ConcertDocumentResponse.from(documentRepository.save(document));
    }

    @Transactional
    public ConcertDocumentResponse createFile(
            UUID actorId,
            UUID concertId,
            String title,
            String description,
            Integer sortOrder,
            MultipartFile file
    ) {
        User author = requireManager(actorId, concertId);
        Concert concert = accessService.requireConcert(concertId);
        DocumentValues values = validate(title, description, null, sortOrder, false);
        documentRepository.lockDocuments("concert-docs:" + concertId);

        List<String> storedKeys = new ArrayList<>();
        try {
            FileStorage.StoredFile stored = storeFile(concertId, file, storedKeys);
            ConcertDocument document = new ConcertDocument();
            document.setConcert(concert);
            document.setCreatedBy(author);
            document.setKind(ConcertDocumentKind.FILE);
            applyCommon(document, values);
            applyFile(document, stored);
            return ConcertDocumentResponse.from(documentRepository.save(document));
        } catch (RuntimeException exception) {
            cleanupFiles(storedKeys);
            throw exception;
        }
    }

    @Transactional
    public ConcertDocumentResponse update(
            UUID actorId,
            UUID concertId,
            UUID documentId,
            UpdateDocumentRequest request
    ) {
        requireManager(actorId, concertId);
        UpdateDocumentRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");
        ConcertDocument document = requireDocument(concertId, documentId);

        boolean isTable = document.getKind() == ConcertDocumentKind.TABLE;
        if (!isTable && ValidationUtils.optionalText(
                safeRequest.content(), "Содержимое таблицы", MAX_CONTENT_LENGTH
        ) != null) {
            throw new BadRequestException(
                    "VALIDATION_ERROR",
                    "Содержимое таблицы недоступно для документа-файла"
            );
        }
        DocumentValues values = validate(
                safeRequest.title(),
                safeRequest.description(),
                safeRequest.content(),
                safeRequest.sortOrder(),
                isTable
        );
        applyCommon(document, values);
        if (isTable) {
            document.setContent(values.content());
        }
        return ConcertDocumentResponse.from(document);
    }

    @Transactional
    public ConcertDocumentResponse replaceFile(
            UUID actorId,
            UUID concertId,
            UUID documentId,
            MultipartFile file
    ) {
        requireManager(actorId, concertId);
        documentRepository.lockDocuments("concert-docs:" + concertId);
        ConcertDocument document = requireDocumentForUpdate(concertId, documentId);
        requireFile(document);

        List<String> storedKeys = new ArrayList<>();
        try {
            FileStorage.StoredFile stored = storeFile(concertId, file, storedKeys);
            FileCleanup.deleteIfNotCommitted(fileStorage, storedKeys);
            String previousKey = document.getFileKey();
            applyFile(document, stored);
            deleteFilesAfterCommit(previousKey == null ? List.of() : List.of(previousKey));
            return ConcertDocumentResponse.from(document);
        } catch (RuntimeException exception) {
            cleanupFiles(storedKeys);
            throw exception;
        }
    }

    @Transactional
    public void delete(UUID actorId, UUID concertId, UUID documentId) {
        requireManager(actorId, concertId);
        documentRepository.lockDocuments("concert-docs:" + concertId);
        ConcertDocument document = requireDocumentForUpdate(concertId, documentId);
        documentRepository.delete(document);
        String key = document.getFileKey();
        deleteFilesAfterCommit(key == null ? List.of() : List.of(key));
    }

    private void requireReadAccess(UUID actorId, UUID concertId) {
        accessService.requireAccess(actorId, concertId);
        accessService.requireConcert(concertId);
    }

    private ConcertDocument requireDocumentForRead(
            UUID actorId,
            UUID concertId,
            UUID documentId
    ) {
        accessService.requireAccess(actorId, concertId);
        accessService.requireConcert(concertId);
        return requireDocument(concertId, documentId);
    }

    private User requireManager(UUID actorId, UUID concertId) {
        return accessService.requireAnyRoleUser(actorId, concertId, ConcertRole.MANAGER);
    }

    private ConcertDocument requireDocumentForUpdate(UUID concertId, UUID documentId) {
        return documentRepository.findForUpdateByIdAndConcertId(documentId, concertId)
                .orElseGet(() -> requireDocument(concertId, documentId));
    }

    private ConcertDocument requireDocument(UUID concertId, UUID documentId) {
        return documentRepository.findByIdAndConcertId(documentId, concertId)
                .orElseThrow(() -> new NotFoundException(
                        "DOCUMENT_NOT_FOUND",
                        "Документ концерта не найден"
                ));
    }

    private void requireFile(ConcertDocument document) {
        if (document.getKind() != ConcertDocumentKind.FILE) {
            throw new BadRequestException(
                    "DOCUMENT_NOT_FILE",
                    "Документ не является файлом"
            );
        }
    }

    private DocumentValues validate(
            String title,
            String description,
            String content,
            Integer sortOrder,
            boolean requireContent
    ) {
        String safeTitle = ValidationUtils.requireText(title, "Заголовок", MAX_TITLE_LENGTH);
        String safeDescription = ValidationUtils.optionalText(
                description, "Описание", MAX_DESCRIPTION_LENGTH
        );
        String safeContent = requireContent
                ? ValidationUtils.requireText(content, "Содержимое таблицы", MAX_CONTENT_LENGTH)
                : null;
        int safeSortOrder = sortOrder == null ? 0 : sortOrder;
        if (safeSortOrder < 0) {
            throw new BadRequestException(
                    "VALIDATION_ERROR",
                    "Порядок сортировки не может быть отрицательным"
            );
        }
        return new DocumentValues(safeTitle, safeDescription, safeContent, safeSortOrder);
    }

    private void applyCommon(ConcertDocument document, DocumentValues values) {
        document.setTitle(values.title());
        document.setDescription(values.description());
        document.setSortOrder(values.sortOrder());
    }

    private void applyFile(ConcertDocument document, FileStorage.StoredFile stored) {
        document.setFileKey(stored.key());
        document.setFileName(stored.originalFilename());
        document.setContentType(stored.contentType());
        document.setSizeBytes(stored.sizeBytes());
        document.setContent(null);
    }

    private FileStorage.StoredFile storeFile(
            UUID concertId,
            MultipartFile file,
            List<String> storedKeys
    ) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("FILE_REQUIRED", "Выберите файл документа");
        }
        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException exception) {
            throw new BadRequestException("FILE_READ_ERROR", "Не удалось прочитать файл");
        }
        if (content.length > MAX_FILE_SIZE_BYTES) {
            throw new BadRequestException(
                    "FILE_TOO_LARGE",
                    "Файл документа не может быть больше 25 МБ"
            );
        }
        String contentType = file.getContentType();
        if (contentType == null || contentType.isBlank()) {
            contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
        }
        FileStorage.StoredFile stored = fileStorage.store(
                "concert-documents/" + concertId,
                file.getOriginalFilename(),
                contentType,
                content
        );
        storedKeys.add(stored.key());
        return stored;
    }

    private void cleanupFiles(List<String> keys) {
        keys.forEach(fileStorage::delete);
    }

    private void deleteFilesAfterCommit(List<String> keys) {
        FileCleanup.deleteAfterCommit(fileStorage, keys);
    }

    private record DocumentValues(
            String title,
            String description,
            String content,
            int sortOrder
    ) {
    }
}
