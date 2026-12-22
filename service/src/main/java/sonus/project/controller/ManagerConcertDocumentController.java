package sonus.project.controller;

import sonus.project.dto.document.ConcertDocumentResponse;
import sonus.project.dto.document.CreateTableDocumentRequest;
import sonus.project.dto.document.UpdateDocumentRequest;
import sonus.project.security.CurrentUserService;
import sonus.project.service.ConcertDocumentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/manager/concerts/{concertId}/documents")
public class ManagerConcertDocumentController {

    private final ConcertDocumentService documentService;
    private final CurrentUserService currentUserService;

    public ManagerConcertDocumentController(
            ConcertDocumentService documentService,
            CurrentUserService currentUserService
    ) {
        this.documentService = documentService;
        this.currentUserService = currentUserService;
    }

    @PostMapping("/table")
    @ResponseStatus(HttpStatus.CREATED)
    public ConcertDocumentResponse createTable(
            @PathVariable UUID concertId,
            @Valid @RequestBody CreateTableDocumentRequest request
    ) {
        return documentService.createTable(currentUserService.requireUserId(), concertId, request);
    }

    @PostMapping("/file")
    @ResponseStatus(HttpStatus.CREATED)
    public ConcertDocumentResponse createFile(
            @PathVariable UUID concertId,
            @RequestParam String title,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) Integer sortOrder,
            @RequestPart("file") MultipartFile file
    ) {
        return documentService.createFile(
                currentUserService.requireUserId(),
                concertId,
                title,
                description,
                sortOrder,
                file
        );
    }

    @PutMapping("/{documentId}")
    public ConcertDocumentResponse update(
            @PathVariable UUID concertId,
            @PathVariable UUID documentId,
            @Valid @RequestBody UpdateDocumentRequest request
    ) {
        return documentService.update(
                currentUserService.requireUserId(),
                concertId,
                documentId,
                request
        );
    }

    @PutMapping("/{documentId}/file")
    public ConcertDocumentResponse replaceFile(
            @PathVariable UUID concertId,
            @PathVariable UUID documentId,
            @RequestPart("file") MultipartFile file
    ) {
        return documentService.replaceFile(
                currentUserService.requireUserId(),
                concertId,
                documentId,
                file
        );
    }

    @DeleteMapping("/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @PathVariable UUID concertId,
            @PathVariable UUID documentId
    ) {
        documentService.delete(currentUserService.requireUserId(), concertId, documentId);
    }
}
