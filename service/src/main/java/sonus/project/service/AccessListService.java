package sonus.project.service;

import sonus.project.common.validation.ValidationUtils;
import sonus.project.dto.accesslist.AccessListEntryRequest;
import sonus.project.dto.accesslist.AccessListEntryResponse;
import sonus.project.entity.AccessListEntry;
import sonus.project.entity.Concert;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.User;
import sonus.project.exception.ConflictException;
import sonus.project.exception.NotFoundException;
import sonus.project.repository.AccessListEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class AccessListService {

    private static final int MAX_NAME_LENGTH = 255;
    private static final int MAX_PHONE_LENGTH = 30;
    private static final int MAX_NOTE_LENGTH = 1000;

    private final AccessListEntryRepository entryRepository;
    private final ConcertAccessService accessService;

    public AccessListService(
            AccessListEntryRepository entryRepository,
            ConcertAccessService accessService
    ) {
        this.entryRepository = entryRepository;
        this.accessService = accessService;
    }

    @Transactional(readOnly = true)
    public List<AccessListEntryResponse> listForScanner(UUID actorId, UUID concertId) {
        accessService.requireAnyRoleUser(
                actorId,
                concertId,
                ConcertRole.SCAN,
                ConcertRole.CONCERT_ADMIN,
                ConcertRole.MANAGER
        );
        accessService.requireConcert(concertId);
        return entryRepository.findByConcertIdOrderByUsedAscFullNameAsc(concertId)
                .stream()
                .map(AccessListEntryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AccessListEntryResponse> listForManager(UUID actorId, UUID concertId) {
        accessService.requireManagerOfConcert(actorId, concertId);
        accessService.requireConcert(concertId);
        return entryRepository.findByConcertIdOrderByUsedAscFullNameAsc(concertId)
                .stream()
                .map(AccessListEntryResponse::from)
                .toList();
    }

    @Transactional
    public AccessListEntryResponse create(
            UUID actorId,
            UUID concertId,
            AccessListEntryRequest request
    ) {
        User creator = accessService.requireAnyRoleUser(
                actorId,
                concertId,
                ConcertRole.MANAGER
        );
        Concert concert = accessService.requireConcert(concertId);

        AccessListEntryRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");
        AccessListEntry entry = new AccessListEntry();
        entry.setConcert(concert);
        entry.setCreatedBy(creator);
        apply(entry, safeRequest);
        entry.setUsed(false);

        return AccessListEntryResponse.from(entryRepository.save(entry));
    }

    @Transactional
    public AccessListEntryResponse update(
            UUID actorId,
            UUID concertId,
            UUID entryId,
            AccessListEntryRequest request
    ) {
        accessService.requireManagerOfConcert(actorId, concertId);
        AccessListEntryRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");
        AccessListEntry entry = requireEntry(concertId, entryId);
        apply(entry, safeRequest);
        return AccessListEntryResponse.from(entry);
    }

    @Transactional
    public void delete(UUID actorId, UUID concertId, UUID entryId) {
        accessService.requireManagerOfConcert(actorId, concertId);
        entryRepository.delete(requireEntry(concertId, entryId));
    }

    @Transactional
    public AccessListEntryResponse check(UUID actorId, UUID concertId, UUID entryId) {
        User checker = accessService.requireAnyRoleUser(
                actorId,
                concertId,
                ConcertRole.SCAN,
                ConcertRole.CONCERT_ADMIN,
                ConcertRole.MANAGER
        );
        AccessListEntry entry = entryRepository.findForCheck(entryId, concertId)
                .orElseThrow(() -> new NotFoundException(
                        "ACCESS_LIST_ENTRY_NOT_FOUND",
                        "Проходка не найдена"
                ));

        if (entry.isUsed()) {
            throw new ConflictException(
                    "ACCESS_LIST_ENTRY_ALREADY_USED",
                    "Проходка уже использована"
            );
        }

        entry.setUsed(true);
        entry.setUsedAt(Instant.now());
        entry.setCheckedBy(checker);
        return AccessListEntryResponse.from(entry);
    }

    private AccessListEntry requireEntry(UUID concertId, UUID entryId) {
        return entryRepository.findByIdAndConcertId(entryId, concertId)
                .orElseThrow(() -> new NotFoundException(
                        "ACCESS_LIST_ENTRY_NOT_FOUND",
                        "Проходка не найдена"
                ));
    }

    private void apply(AccessListEntry entry, AccessListEntryRequest request) {
        entry.setFullName(ValidationUtils.requireText(
                request.fullName(),
                "Имя гостя",
                MAX_NAME_LENGTH
        ));
        entry.setPhone(ValidationUtils.optionalText(
                request.phone(),
                "Телефон",
                MAX_PHONE_LENGTH
        ));
        entry.setNote(ValidationUtils.optionalText(
                request.note(),
                "Примечание",
                MAX_NOTE_LENGTH
        ));
    }
}
