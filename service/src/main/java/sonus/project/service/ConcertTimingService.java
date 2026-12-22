package sonus.project.service;

import sonus.project.common.validation.ValidationUtils;
import sonus.project.dto.timing.TimingRequest;
import sonus.project.dto.timing.TimingResponse;
import sonus.project.entity.Concert;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.ConcertTiming;
import sonus.project.entity.TimingType;
import sonus.project.exception.BadRequestException;
import sonus.project.exception.ConflictException;
import sonus.project.exception.NotFoundException;
import sonus.project.repository.ConcertTimingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class ConcertTimingService {

    private static final int MAX_TITLE_LENGTH = 255;
    private static final int MAX_DESCRIPTION_LENGTH = 1000;

    private final ConcertTimingRepository timingRepository;
    private final ConcertAccessService accessService;

    public ConcertTimingService(
            ConcertTimingRepository timingRepository,
            ConcertAccessService accessService
    ) {
        this.timingRepository = timingRepository;
        this.accessService = accessService;
    }

    @Transactional(readOnly = true)
    public List<TimingResponse> listForScanner(UUID actorId, UUID concertId) {
        accessService.requireAnyRoleUser(
                actorId,
                concertId,
                ConcertRole.SCAN,
                ConcertRole.CONCERT_ADMIN,
                ConcertRole.MANAGER
        );
        accessService.requireConcert(concertId);
        return list(concertId);
    }

    @Transactional(readOnly = true)
    public List<TimingResponse> listForManager(UUID actorId, UUID concertId) {
        accessService.requireManagerOfConcert(actorId, concertId);
        accessService.requireConcert(concertId);
        return list(concertId);
    }

    @Transactional
    public TimingResponse create(UUID actorId, UUID concertId, TimingRequest request) {
        accessService.requireManagerOfConcert(actorId, concertId);
        Concert concert = accessService.requireConcert(concertId);

        TimingRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");
        TimingValues values = validate(safeRequest);
        ensureSingleDoorsOpen(concertId, values.type(), null);

        ConcertTiming timing = new ConcertTiming();
        timing.setConcert(concert);
        apply(timing, values);
        return TimingResponse.from(timingRepository.save(timing));
    }

    @Transactional
    public TimingResponse update(
            UUID actorId,
            UUID concertId,
            UUID timingId,
            TimingRequest request
    ) {
        accessService.requireManagerOfConcert(actorId, concertId);
        TimingRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");
        TimingValues values = validate(safeRequest);
        ConcertTiming timing = timingRepository.findByIdAndConcertId(timingId, concertId)
                .orElseThrow(() -> new NotFoundException(
                        "TIMING_NOT_FOUND",
                        "Позиция тайминга не найдена"
                ));
        ensureSingleDoorsOpen(concertId, values.type(), timingId);
        apply(timing, values);
        return TimingResponse.from(timing);
    }

    @Transactional
    public void delete(UUID actorId, UUID concertId, UUID timingId) {
        accessService.requireManagerOfConcert(actorId, concertId);
        ConcertTiming timing = timingRepository.findByIdAndConcertId(timingId, concertId)
                .orElseThrow(() -> new NotFoundException(
                        "TIMING_NOT_FOUND",
                        "Позиция тайминга не найдена"
                ));
        timingRepository.delete(timing);
    }

    private List<TimingResponse> list(UUID concertId) {
        return timingRepository.findByConcertIdOrderBySortOrderAsc(concertId)
                .stream()
                .map(TimingResponse::from)
                .toList();
    }

    private void ensureSingleDoorsOpen(UUID concertId, TimingType type, UUID currentId) {
        if (type != TimingType.DOORS_OPEN) {
            return;
        }
        boolean exists = currentId == null
                ? timingRepository.existsByConcertIdAndType(concertId, type)
                : timingRepository.existsByConcertIdAndTypeAndIdNot(concertId, type, currentId);
        if (exists) {
            throw new ConflictException(
                    "TIMING_DOORS_OPEN_EXISTS",
                    "В тайминге уже есть открытие входа"
            );
        }
    }

    private TimingValues validate(TimingRequest request) {
        String title = ValidationUtils.requireText(
                request.title(),
                "Заголовок",
                MAX_TITLE_LENGTH
        );
        String description = ValidationUtils.optionalText(
                request.description(),
                "Описание",
                MAX_DESCRIPTION_LENGTH
        );
        TimingType type = request.type() == null ? TimingType.OTHER : request.type();
        Instant startsAt = ValidationUtils.requireField(request.startsAt(), "Время начала");
        Instant endsAt = request.endsAt();
        if (endsAt != null && endsAt.isBefore(startsAt)) {
            throw new BadRequestException(
                    "VALIDATION_ERROR",
                    "Время окончания не может быть раньше времени начала"
            );
        }
        int sortOrder = request.sortOrder() == null ? 0 : request.sortOrder();
        if (sortOrder < 0) {
            throw new BadRequestException(
                    "VALIDATION_ERROR",
                    "Порядок сортировки не может быть отрицательным"
            );
        }
        return new TimingValues(title, description, type, startsAt, endsAt, sortOrder);
    }

    private void apply(ConcertTiming timing, TimingValues values) {
        timing.setTitle(values.title());
        timing.setDescription(values.description());
        timing.setType(values.type());
        timing.setStartsAt(values.startsAt());
        timing.setEndsAt(values.endsAt());
        timing.setSortOrder(values.sortOrder());
    }

    private record TimingValues(
            String title,
            String description,
            TimingType type,
            Instant startsAt,
            Instant endsAt,
            int sortOrder
    ) {
    }
}
