package sonus.project.controller;

import sonus.project.dto.document.ConcertDocumentResponse;
import sonus.project.security.CurrentUserService;
import sonus.project.service.ConcertDocumentService;
import sonus.project.service.DownloadedFile;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/concerts/{concertId}/documents")
public class ConcertDocumentController {

    private final ConcertDocumentService documentService;
    private final CurrentUserService currentUserService;

    public ConcertDocumentController(
            ConcertDocumentService documentService,
            CurrentUserService currentUserService
    ) {
        this.documentService = documentService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public List<ConcertDocumentResponse> list(@PathVariable UUID concertId) {
        return documentService.list(currentUserService.requireUserId(), concertId);
    }

    @GetMapping("/{documentId}")
    public ConcertDocumentResponse get(
            @PathVariable UUID concertId,
            @PathVariable UUID documentId
    ) {
        return documentService.get(currentUserService.requireUserId(), concertId, documentId);
    }

    @GetMapping("/{documentId}/file")
    public ResponseEntity<Resource> download(
            @PathVariable UUID concertId,
            @PathVariable UUID documentId
    ) {
        DownloadedFile file = documentService.download(
                currentUserService.requireUserId(),
                concertId,
                documentId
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
