package sonus.project.service;

import sonus.project.common.validation.ValidationUtils;
import sonus.project.dto.concert.ConcertPinnedInfoRequest;
import sonus.project.dto.common.PageResponse;
import sonus.project.dto.concert.ConcertRequest;
import sonus.project.dto.concert.ConcertResponse;
import sonus.project.dto.concert.ConcertStatusRequest;
import sonus.project.entity.Concert;
import sonus.project.entity.ConcertDocument;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.ConcertStatus;
import sonus.project.entity.Employment;
import sonus.project.entity.EmploymentStatus;
import sonus.project.entity.User;
import sonus.project.exception.ConflictException;
import sonus.project.repository.ConcertDocumentRepository;
import sonus.project.repository.ConcertRepository;
import sonus.project.repository.EmploymentRepository;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class ConcertService {

    private static final Map<ConcertStatus, Set<ConcertStatus>> ALLOWED_TRANSITIONS = Map.of(
            ConcertStatus.DRAFT, EnumSet.of(ConcertStatus.PUBLISHED, ConcertStatus.CANCELLED),
            ConcertStatus.PUBLISHED, EnumSet.of(ConcertStatus.COMPLETED, ConcertStatus.CANCELLED),
            ConcertStatus.CANCELLED, EnumSet.noneOf(ConcertStatus.class),
            ConcertStatus.COMPLETED, EnumSet.noneOf(ConcertStatus.class)
    );

    private final ConcertRepository concertRepository;
    private final EmploymentRepository employmentRepository;
    private final ConcertAccessService accessService;
    private final ConcertDocumentRepository documentRepository;
    private final FileStorage fileStorage;

    public ConcertService(
            ConcertRepository concertRepository,
            EmploymentRepository employmentRepository,
            ConcertAccessService accessService,
            ConcertDocumentRepository documentRepository,
            FileStorage fileStorage
    ) {
        this.concertRepository = concertRepository;
        this.employmentRepository = employmentRepository;
        this.accessService = accessService;
        this.documentRepository = documentRepository;
        this.fileStorage = fileStorage;
    }

    @Transactional
    public ConcertResponse create(UUID actorId, ConcertRequest request) {
        User creator = accessService.requirePlatformManagerOrAdmin(actorId);
        ConcertRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");

        Concert concert = new Concert();
        applyRequest(concert, safeRequest);
        concert.setStatus(ConcertStatus.DRAFT);
        concert.setCreatedBy(creator);
        concertRepository.save(concert);

        Employment employment = new Employment();
        employment.setUser(creator);
        employment.setConcert(concert);
        employment.setRole(ConcertRole.MANAGER);
        employment.setStatus(EmploymentStatus.ACTIVE);
        employmentRepository.save(employment);

        return ConcertResponse.from(concert);
    }

    @Transactional(readOnly = true)
    public ConcertResponse get(UUID actorId, UUID concertId) {
        accessService.requireAccess(actorId, concertId);
        Concert concert = accessService.requireConcert(concertId);
        return ConcertResponse.from(concert);
    }

    @Transactional(readOnly = true)
    public PageResponse<ConcertResponse> listVisible(UUID actorId, int page, int size) {
        User actor = accessService.requireActiveUser(actorId);
        var pageable = ValidationUtils.pageRequest(page, size);
        Instant now = Instant.now();

        Page<Concert> concerts = actor.isAdmin()
                ? concertRepository.findAllForListing(now, pageable)
                : concertRepository.findVisibleForUser(
                        actorId,
                        EmploymentStatus.ACTIVE,
                        now,
                        pageable
                );
        return PageResponse.from(concerts, ConcertResponse::from);
    }

    @Transactional(readOnly = true)
    public PageResponse<ConcertResponse> listAll(UUID actorId, int page, int size) {
        accessService.requireAdmin(actorId);
        var pageable = ValidationUtils.pageRequest(page, size);
        return PageResponse.from(
                concertRepository.findAllForListing(Instant.now(), pageable),
                ConcertResponse::from
        );
    }

    @Transactional
    public ConcertResponse update(UUID actorId, UUID concertId, ConcertRequest request) {
        accessService.requireManagerOfConcert(actorId, concertId);
        Concert concert = accessService.requireConcertForUpdate(concertId);

        if (concert.getStatus() != ConcertStatus.DRAFT) {
            throw new ConflictException(
                    "CONCERT_NOT_EDITABLE",
                    "Редактировать концерт можно только в статусе DRAFT"
            );
        }

        ConcertRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");
        applyRequest(concert, safeRequest);
        return ConcertResponse.from(concert);
    }

    @Transactional
    public ConcertResponse changeStatus(UUID actorId, UUID concertId, ConcertStatusRequest request) {
        accessService.requireManagerOfConcert(actorId, concertId);
        Concert concert = accessService.requireConcertForUpdate(concertId);

        ConcertStatusRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");
        ConcertStatus newStatus = ValidationUtils.requireField(safeRequest.status(), "Статус");

        if (concert.getStatus() == newStatus) {
            return ConcertResponse.from(concert);
        }

        Set<ConcertStatus> allowed = ALLOWED_TRANSITIONS.getOrDefault(
                concert.getStatus(),
                Set.of()
        );
        if (!allowed.contains(newStatus)) {
            throw new ConflictException(
                    "INVALID_STATUS_TRANSITION",
                    "Недопустимый переход статуса: " + concert.getStatus() + " -> " + newStatus
            );
        }

        concert.setStatus(newStatus);
        return ConcertResponse.from(concert);
    }

    @Transactional
    public ConcertResponse updatePinnedInfo(
            UUID actorId,
            UUID concertId,
            ConcertPinnedInfoRequest request
    ) {
        accessService.requireManagerOfConcert(actorId, concertId);
        Concert concert = accessService.requireConcertForUpdate(concertId);

        ConcertPinnedInfoRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");
        concert.setPinnedText(ValidationUtils.optionalText(
                safeRequest.pinnedText(), "Закреплённое описание", 8000
        ));
        concert.setContacts(ValidationUtils.optionalText(
                safeRequest.contacts(), "Контакты", 2000
        ));
        return ConcertResponse.from(concert);
    }

    @Transactional
    public void delete(UUID actorId, UUID concertId) {
        accessService.requireAdmin(actorId);
                        documentRepository.lockDocuments("concert-docs:" + concertId);
        Concert concert = accessService.requireConcertForUpdate(concertId);
        List<String> fileKeys = documentRepository.findByConcertIdAndFileKeyIsNotNull(concertId)
                .stream()
                .map(ConcertDocument::getFileKey)
                .toList();
        concertRepository.delete(concert);
        deleteFilesAfterCommit(fileKeys);
    }

    private void deleteFilesAfterCommit(List<String> keys) {
        if (keys.isEmpty()) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    keys.forEach(fileStorage::delete);
                }
            });
        } else {
            keys.forEach(fileStorage::delete);
        }
    }

    private void applyRequest(Concert concert, ConcertRequest request) {
        concert.setTitle(ValidationUtils.requireText(request.title(), "Название", 255));
        concert.setDescription(ValidationUtils.optionalText(request.description(), "Описание", 4000));
        concert.setCity(ValidationUtils.requireText(request.city(), "Город", 120));
        concert.setVenue(ValidationUtils.requireText(request.venue(), "Площадка", 255));
        concert.setStartsAt(ValidationUtils.requireField(request.startsAt(), "Дата и время начала"));
    }
}
