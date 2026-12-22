package sonus.project.service;

import sonus.project.common.validation.ValidationUtils;
import sonus.project.dto.rider.PurchaseRiderItemRequest;
import sonus.project.dto.rider.RiderItemRequest;
import sonus.project.dto.rider.RiderItemResponse;
import sonus.project.dto.rider.RiderResponse;
import sonus.project.entity.Concert;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.Rider;
import sonus.project.entity.RiderItem;
import sonus.project.entity.RiderStatus;
import sonus.project.entity.User;
import sonus.project.exception.BadRequestException;
import sonus.project.exception.ConflictException;
import sonus.project.exception.NotFoundException;
import sonus.project.repository.RiderItemRepository;
import sonus.project.repository.RiderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class RiderService {

    private static final int MAX_NAME_LENGTH = 255;
    private static final int MAX_DESCRIPTION_LENGTH = 2000;
    private static final int MAX_UNIT_LENGTH = 30;

    private static final ConcertRole[] VIEWER_ROLES = {
            ConcertRole.CONCERT_ADMIN,
            ConcertRole.MANAGER
    };

    private final RiderRepository riderRepository;
    private final RiderItemRepository riderItemRepository;
    private final ConcertAccessService accessService;

    public RiderService(
            RiderRepository riderRepository,
            RiderItemRepository riderItemRepository,
            ConcertAccessService accessService
    ) {
        this.riderRepository = riderRepository;
        this.riderItemRepository = riderItemRepository;
        this.accessService = accessService;
    }

    @Transactional(readOnly = true)
    public RiderResponse get(UUID actorId, UUID concertId) {
        accessService.requireAnyRoleUser(actorId, concertId, VIEWER_ROLES);
        accessService.requireConcert(concertId);
        return toResponse(requireRider(concertId));
    }

    @Transactional
    public RiderItemResponse addItem(UUID actorId, UUID concertId, RiderItemRequest request) {
        accessService.requireManagerOfConcert(actorId, concertId);
        Concert concert = accessService.requireConcert(concertId);
        User actor = accessService.requireActiveUser(actorId);
        RiderItemValues values = validate(request);

                        riderRepository.lockCreation("rider-create:" + concertId);
        Rider rider = riderRepository.findForUpdateByConcertId(concertId)
                .orElseGet(() -> createRider(concert, actor));
        requireEditable(rider);

        RiderItem item = new RiderItem();
        item.setRider(rider);
        apply(item, values);
        return RiderItemResponse.from(riderItemRepository.save(item));
    }

    @Transactional
    public RiderItemResponse updateItem(
            UUID actorId,
            UUID concertId,
            UUID itemId,
            RiderItemRequest request
    ) {
        accessService.requireManagerOfConcert(actorId, concertId);
        accessService.requireConcert(concertId);
        Rider rider = requireRiderForUpdate(concertId);
        requireEditable(rider);

        RiderItem item = requireItem(rider, itemId);
        apply(item, validate(request));
        return RiderItemResponse.from(item);
    }

    @Transactional
    public void deleteItem(UUID actorId, UUID concertId, UUID itemId) {
        accessService.requireManagerOfConcert(actorId, concertId);
        accessService.requireConcert(concertId);
        Rider rider = requireRiderForUpdate(concertId);
        requireEditable(rider);
        riderItemRepository.delete(requireItem(rider, itemId));
    }

    @Transactional
    public RiderResponse confirm(UUID actorId, UUID concertId) {
        accessService.requireManagerOfConcert(actorId, concertId);
        accessService.requireConcert(concertId);
        Rider rider = requireRiderForUpdate(concertId);

        if (rider.getStatus() != RiderStatus.DRAFT) {
            throw new ConflictException(
                    "RIDER_ALREADY_CONFIRMED",
                    "Райдер уже подтверждён"
            );
        }
        if (riderItemRepository.countByRiderId(rider.getId()) == 0) {
            throw new ConflictException(
                    "RIDER_EMPTY",
                    "Нельзя подтвердить пустой райдер"
            );
        }

        User actor = accessService.requireActiveUser(actorId);
        rider.setStatus(RiderStatus.CONFIRMED);
        rider.setConfirmedBy(actor);
        rider.setConfirmedAt(Instant.now());
        riderRepository.save(rider);

        return toResponse(rider);
    }

    @Transactional
    public RiderResponse complete(UUID actorId, UUID concertId) {
        accessService.requireManagerOfConcert(actorId, concertId);
        accessService.requireConcert(concertId);
        Rider rider = requireRiderForUpdate(concertId);

        if (rider.getStatus() == RiderStatus.COMPLETED) {
            throw new ConflictException(
                    "RIDER_ALREADY_COMPLETED",
                    "Райдер уже завершён"
            );
        }
        if (rider.getStatus() != RiderStatus.CONFIRMED) {
            throw new ConflictException(
                    "RIDER_NOT_CONFIRMED",
                    "Завершать можно только подтверждённый райдер"
            );
        }

        long total = riderItemRepository.countByRiderId(rider.getId());
        long purchased = riderItemRepository.countByRiderIdAndPurchasedTrue(rider.getId());
        if (total == 0 || purchased != total) {
            throw new ConflictException(
                    "RIDER_NOT_FULLY_PURCHASED",
                    "Райдер можно завершить только после закупки всех позиций"
            );
        }

        rider.setStatus(RiderStatus.COMPLETED);
        riderRepository.save(rider);
        return toResponse(rider);
    }

    @Transactional
    public RiderItemResponse setPurchased(
            UUID actorId,
            UUID concertId,
            UUID itemId,
            PurchaseRiderItemRequest request
    ) {
        accessService.requireAnyRoleUser(actorId, concertId, VIEWER_ROLES);
        accessService.requireConcert(concertId);
        Rider rider = requireRiderForUpdate(concertId);

        if (rider.getStatus() == RiderStatus.DRAFT) {
            throw new ConflictException(
                    "RIDER_NOT_CONFIRMED",
                    "Отмечать закупки можно только после подтверждения райдера"
            );
        }
        if (rider.getStatus() == RiderStatus.COMPLETED) {
            throw new ConflictException(
                    "RIDER_COMPLETED",
                    "Райдер завершён, изменять отметки закупки нельзя"
            );
        }

        RiderItem item = requireItem(rider, itemId);
        PurchaseRiderItemRequest safeRequest = ValidationUtils.requireField(
                request,
                "Тело запроса"
        );
        boolean purchased = ValidationUtils.requireField(
                safeRequest.purchased(),
                "Признак закупки"
        );

        if (purchased) {
            if (!item.isPurchased()) {
                item.setPurchased(true);
                item.setPurchasedBy(accessService.requireActiveUser(actorId));
                item.setPurchasedAt(Instant.now());
            }
        } else {
            item.setPurchased(false);
            item.setPurchasedBy(null);
            item.setPurchasedAt(null);
        }

        return RiderItemResponse.from(item);
    }

    private Rider createRider(Concert concert, User actor) {
        Rider rider = new Rider();
        rider.setConcert(concert);
        rider.setStatus(RiderStatus.DRAFT);
        rider.setCreatedBy(actor);
        return riderRepository.save(rider);
    }

    private Rider requireRider(UUID concertId) {
        return riderRepository.findByConcertId(concertId)
                .orElseThrow(() -> new NotFoundException(
                        "RIDER_NOT_FOUND",
                        "Райдер этого концерта ещё не создан"
                ));
    }

    private Rider requireRiderForUpdate(UUID concertId) {
        return riderRepository.findForUpdateByConcertId(concertId)
                .orElseThrow(() -> new NotFoundException(
                        "RIDER_NOT_FOUND",
                        "Райдер этого концерта ещё не создан"
                ));
    }

    private RiderItem requireItem(Rider rider, UUID itemId) {
        UUID safeItemId = ValidationUtils.requireField(itemId, "ID позиции райдера");
        return riderItemRepository.findByIdAndRiderId(safeItemId, rider.getId())
                .orElseThrow(() -> new NotFoundException(
                        "RIDER_ITEM_NOT_FOUND",
                        "Позиция райдера не найдена"
                ));
    }

    private void requireEditable(Rider rider) {
        if (rider.getStatus() != RiderStatus.DRAFT) {
            throw new ConflictException(
                    "RIDER_NOT_EDITABLE",
                    "Редактировать райдер можно только до подтверждения"
            );
        }
    }

    private RiderResponse toResponse(Rider rider) {
        List<RiderItem> items = riderItemRepository
                .findByRiderIdOrderByNameAsc(rider.getId());
        return RiderResponse.from(rider, items);
    }

    private RiderItemValues validate(RiderItemRequest request) {
        RiderItemRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");

        String name = ValidationUtils.requireText(
                safeRequest.name(),
                "Название",
                MAX_NAME_LENGTH
        );
        String description = ValidationUtils.optionalText(
                safeRequest.description(),
                "Описание",
                MAX_DESCRIPTION_LENGTH
        );
        Integer quantity = ValidationUtils.requireField(
                safeRequest.quantity(),
                "Количество"
        );
        if (quantity <= 0) {
            throw new BadRequestException(
                    "VALIDATION_ERROR",
                    "Количество должно быть положительным"
            );
        }
        String unit = ValidationUtils.optionalText(
                safeRequest.unit(),
                "Единица измерения",
                MAX_UNIT_LENGTH
        );

        return new RiderItemValues(name, description, quantity, unit);
    }

    private void apply(RiderItem item, RiderItemValues values) {
        item.setName(values.name());
        item.setDescription(values.description());
        item.setQuantity(values.quantity());
        item.setUnit(values.unit());
    }

    private record RiderItemValues(
            String name,
            String description,
            int quantity,
            String unit
    ) {
    }
}
