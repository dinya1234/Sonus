package sonus.project.service;

import sonus.project.common.validation.ValidationUtils;
import sonus.project.dto.merch.MerchItemRequest;
import sonus.project.dto.merch.MerchItemResponse;
import sonus.project.dto.merch.MerchOperationResponse;
import sonus.project.dto.merch.MerchStatsResponse;
import sonus.project.dto.merch.SellMerchItemRequest;
import sonus.project.dto.merch.SellMerchRequest;
import sonus.project.entity.Concert;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.MerchItem;
import sonus.project.entity.MerchOperation;
import sonus.project.entity.MerchOperationItem;
import sonus.project.entity.User;
import sonus.project.exception.BadRequestException;
import sonus.project.exception.ConflictException;
import sonus.project.exception.NotFoundException;
import sonus.project.repository.MerchItemRepository;
import sonus.project.repository.MerchOperationItemRepository;
import sonus.project.repository.MerchOperationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class MerchService {

    private static final int MAX_NAME_LENGTH = 255;
    private static final int MAX_DESCRIPTION_LENGTH = 2000;
    private static final int MAX_IMAGE_URL_LENGTH = 2048;
    private static final int MAX_IDEMPOTENCY_KEY_LENGTH = 100;
    private static final int PRICE_SCALE = 2;

    private static final ConcertRole[] SELLER_ROLES = {
            ConcertRole.MERCH,
            ConcertRole.CONCERT_ADMIN,
            ConcertRole.MANAGER
    };

    private final MerchItemRepository merchItemRepository;
    private final MerchOperationRepository operationRepository;
    private final MerchOperationItemRepository operationItemRepository;
    private final ConcertAccessService accessService;

    public MerchService(
            MerchItemRepository merchItemRepository,
            MerchOperationRepository operationRepository,
            MerchOperationItemRepository operationItemRepository,
            ConcertAccessService accessService
    ) {
        this.merchItemRepository = merchItemRepository;
        this.operationRepository = operationRepository;
        this.operationItemRepository = operationItemRepository;
        this.accessService = accessService;
    }

    @Transactional(readOnly = true)
    public List<MerchItemResponse> listItems(UUID actorId, UUID concertId) {
        accessService.requireAnyRoleUser(actorId, concertId, SELLER_ROLES);
        accessService.requireConcert(concertId);
        return list(concertId);
    }

    @Transactional(readOnly = true)
    public List<MerchItemResponse> listForManager(UUID actorId, UUID concertId) {
        accessService.requireManagerOfConcert(actorId, concertId);
        accessService.requireConcert(concertId);
        return list(concertId);
    }

    @Transactional
    public MerchItemResponse createItem(
            UUID actorId,
            UUID concertId,
            MerchItemRequest request
    ) {
        accessService.requireManagerOfConcert(actorId, concertId);
        Concert concert = accessService.requireConcert(concertId);

        MerchItem item = new MerchItem();
        item.setConcert(concert);
        apply(item, validate(request));
        return MerchItemResponse.from(merchItemRepository.save(item));
    }

    @Transactional
    public MerchItemResponse updateItem(
            UUID actorId,
            UUID concertId,
            UUID itemId,
            MerchItemRequest request
    ) {
        accessService.requireManagerOfConcert(actorId, concertId);
        MerchItem item = requireItem(concertId, itemId);
        apply(item, validate(request));
        return MerchItemResponse.from(item);
    }

    @Transactional
    public void deleteItem(UUID actorId, UUID concertId, UUID itemId) {
        accessService.requireManagerOfConcert(actorId, concertId);
        MerchItem item = requireItem(concertId, itemId);
                        item = merchItemRepository.findForUpdate(itemId, concertId).orElse(item);
        if (operationItemRepository.existsByMerchItemId(itemId)) {
            throw new ConflictException(
                    "MERCH_ITEM_IN_USE",
                    "Товар уже участвовал в продажах и не может быть удалён"
            );
        }
        merchItemRepository.delete(item);
    }

    @Transactional
    public MerchOperationResponse sell(
            UUID actorId,
            UUID concertId,
            String idempotencyKey,
            SellMerchRequest request
    ) {
        User seller = accessService.requireAnyRoleUser(actorId, concertId, SELLER_ROLES);
        Concert concert = accessService.requireConcert(concertId);

        String key = ValidationUtils.requireText(
                idempotencyKey,
                "Заголовок Idempotency-Key",
                MAX_IDEMPOTENCY_KEY_LENGTH
        );

        List<SellMerchItemRequest> requestedItems = normalizeLines(
                ValidationUtils.requireField(request, "Тело запроса").items()
        );
        String requestHash = requestHash(actorId, requestedItems);

                        operationRepository.lockIdempotencyKey(concertId + ":" + key);

        Optional<MerchOperation> existing = operationRepository
                .findByConcertIdAndIdempotencyKey(concertId, key);
        if (existing.isPresent()) {
            return replay(existing.get(), requestHash);
        }

        List<SaleLine> saleLines = lockAndCheck(concertId, requestedItems);

        BigDecimal total = saleLines.stream()
                .map(SaleLine::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(PRICE_SCALE, RoundingMode.HALF_UP);

        MerchOperation operation = new MerchOperation();
        operation.setConcert(concert);
        operation.setSeller(seller);
        operation.setTotalAmount(total);
        operation.setIdempotencyKey(key);
        operation.setRequestHash(requestHash);
                        operationRepository.saveAndFlush(operation);

        List<MerchOperationItem> savedItems = new ArrayList<>(saleLines.size());
        for (SaleLine line : saleLines) {
            line.item().setAvailableQuantity(
                    line.item().getAvailableQuantity() - line.quantity()
            );

            MerchOperationItem operationItem = new MerchOperationItem();
            operationItem.setOperation(operation);
            operationItem.setMerchItem(line.item());
            operationItem.setQuantity(line.quantity());
            operationItem.setUnitPrice(line.unitPrice());
            operationItem.setLineTotal(line.lineTotal());
            savedItems.add(operationItemRepository.save(operationItem));
        }

        return MerchOperationResponse.from(operation, savedItems);
    }

    @Transactional(readOnly = true)
    public List<MerchOperationResponse> listOperations(UUID actorId, UUID concertId) {
        User actor = accessService.requireAnyRoleUser(actorId, concertId, SELLER_ROLES);
        accessService.requireConcert(concertId);

        boolean seesAll = actor.isAdmin()
                || accessService.hasAnyRole(
                        actorId,
                        concertId,
                        ConcertRole.CONCERT_ADMIN,
                        ConcertRole.MANAGER
                );

        List<MerchOperation> operations = seesAll
                ? operationRepository.findByConcertIdOrderByCreatedAtDesc(concertId)
                : operationRepository.findByConcertIdAndSellerIdOrderByCreatedAtDesc(
                        concertId,
                        actorId
                );

        return toResponses(operations);
    }

    @Transactional(readOnly = true)
    public MerchStatsResponse stats(UUID actorId, UUID concertId) {
        accessService.requireAnyRoleUser(actorId, concertId, SELLER_ROLES);
        accessService.requireConcert(concertId);

        long itemsTotal = merchItemRepository.countByConcertId(concertId);
        long itemsRemaining = valueOrZero(
                merchItemRepository.sumAvailableQuantityByConcertId(concertId)
        );
        long itemsSold = valueOrZero(
                operationItemRepository.sumQuantityByConcertId(concertId)
        );
        long operationsCount = operationRepository.countByConcertId(concertId);
        BigDecimal revenue = operationRepository.sumTotalAmountByConcertId(concertId);

        return new MerchStatsResponse(
                concertId,
                itemsTotal,
                itemsSold,
                itemsRemaining,
                operationsCount,
                revenue == null ? BigDecimal.ZERO.setScale(PRICE_SCALE) : revenue
        );
    }

    private List<MerchItemResponse> list(UUID concertId) {
        return merchItemRepository.findByConcertIdOrderByNameAsc(concertId)
                .stream()
                .map(MerchItemResponse::from)
                .toList();
    }

    private MerchItem requireItem(UUID concertId, UUID itemId) {
        return merchItemRepository.findByIdAndConcertId(itemId, concertId)
                .orElseThrow(() -> new NotFoundException(
                        "MERCH_ITEM_NOT_FOUND",
                        "Товар мерча не найден"
                ));
    }

    private List<SaleLine> lockAndCheck(
            UUID concertId,
            List<SellMerchItemRequest> requestedItems
    ) {
        List<SellMerchItemRequest> ordered = requestedItems.stream()
                .sorted(Comparator.comparing(line -> line.itemId().toString()))
                .toList();

        List<SaleLine> lines = new ArrayList<>(ordered.size());
        for (SellMerchItemRequest requested : ordered) {
            MerchItem item = merchItemRepository.findForUpdate(requested.itemId(), concertId)
                    .orElseThrow(() -> new NotFoundException(
                            "MERCH_ITEM_NOT_FOUND",
                            "Товар мерча не найден"
                    ));

            if (item.getAvailableQuantity() < requested.quantity()) {
                throw new ConflictException(
                        "MERCH_OUT_OF_STOCK",
                        "Недостаточно товара «" + item.getName() + "»: "
                                + "доступно " + item.getAvailableQuantity()
                                + ", запрошено " + requested.quantity()
                );
            }

            BigDecimal unitPrice = item.getPrice().setScale(PRICE_SCALE, RoundingMode.HALF_UP);
            BigDecimal lineTotal = unitPrice
                    .multiply(BigDecimal.valueOf(requested.quantity()))
                    .setScale(PRICE_SCALE, RoundingMode.HALF_UP);
            lines.add(new SaleLine(item, requested.quantity(), unitPrice, lineTotal));
        }
        return lines;
    }

    private List<SellMerchItemRequest> normalizeLines(List<SellMerchItemRequest> items) {
        if (items == null || items.isEmpty()) {
            throw new BadRequestException(
                    "VALIDATION_ERROR",
                    "Список товаров не может быть пустым"
            );
        }

        Map<UUID, Integer> quantities = new LinkedHashMap<>();
        for (SellMerchItemRequest line : items) {
            if (line == null) {
                throw new BadRequestException("VALIDATION_ERROR", "Позиция продажи обязательна");
            }
            UUID itemId = ValidationUtils.requireField(line.itemId(), "Товар");
            Integer quantity = ValidationUtils.requireField(line.quantity(), "Количество");
            if (quantity <= 0) {
                throw new BadRequestException(
                        "VALIDATION_ERROR",
                        "Количество товара должно быть положительным"
                );
            }
            int merged;
            try {
                merged = Math.addExact(quantities.getOrDefault(itemId, 0), quantity);
            } catch (ArithmeticException exception) {
                throw new BadRequestException(
                        "VALIDATION_ERROR",
                        "Количество товара слишком велико"
                );
            }
            quantities.put(itemId, merged);
        }

        return quantities.entrySet().stream()
                .map(entry -> new SellMerchItemRequest(entry.getKey(), entry.getValue()))
                .toList();
    }

    private MerchOperationResponse replay(MerchOperation operation, String expectedHash) {
        if (!expectedHash.equals(operation.getRequestHash())) {
            throw new ConflictException(
                    "IDEMPOTENCY_KEY_REUSED",
                    "Idempotency-Key уже использован для другой продажи"
            );
        }

        List<MerchOperationItem> items = operationItemRepository
                .findByOperationIdInWithItem(List.of(operation.getId()));
        return MerchOperationResponse.from(operation, items);
    }

    static String requestHash(UUID sellerId, List<SellMerchItemRequest> items) {
        String canonical = items.stream()
                .sorted(Comparator.comparing(line -> line.itemId().toString()))
                .map(line -> line.itemId() + ":" + line.quantity())
                .collect(Collectors.joining("|"));
        return sha256(sellerId + "|" + canonical);
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("Алгоритм SHA-256 недоступен", exception);
        }
    }

    private List<MerchOperationResponse> toResponses(List<MerchOperation> operations) {
        if (operations.isEmpty()) {
            return List.of();
        }

        List<UUID> operationIds = operations.stream().map(MerchOperation::getId).toList();
        Map<UUID, List<MerchOperationItem>> itemsByOperation = new LinkedHashMap<>();
        for (MerchOperationItem item : operationItemRepository.findByOperationIdInWithItem(operationIds)) {
            itemsByOperation
                    .computeIfAbsent(item.getOperation().getId(), key -> new ArrayList<>())
                    .add(item);
        }

        return operations.stream()
                .map(operation -> MerchOperationResponse.from(
                        operation,
                        itemsByOperation.getOrDefault(operation.getId(), List.of())
                ))
                .toList();
    }

    private MerchItemValues validate(MerchItemRequest request) {
        MerchItemRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");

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
        BigDecimal price = requirePrice(safeRequest.price());
        Integer availableQuantity = ValidationUtils.requireField(
                safeRequest.availableQuantity(),
                "Количество"
        );
        if (availableQuantity < 0) {
            throw new BadRequestException(
                    "VALIDATION_ERROR",
                    "Количество не может быть отрицательным"
            );
        }
        String imageUrl = ValidationUtils.optionalText(
                safeRequest.imageUrl(),
                "Ссылка на изображение",
                MAX_IMAGE_URL_LENGTH
        );

        return new MerchItemValues(name, description, price, availableQuantity, imageUrl);
    }

    private BigDecimal requirePrice(BigDecimal price) {
        BigDecimal value = ValidationUtils.requireField(price, "Цена");
        if (value.signum() < 0) {
            throw new BadRequestException("VALIDATION_ERROR", "Цена не может быть отрицательной");
        }
        try {
            return value.setScale(PRICE_SCALE, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new BadRequestException(
                    "VALIDATION_ERROR",
                    "Цена не может иметь больше двух знаков после запятой"
            );
        }
    }

    private void apply(MerchItem item, MerchItemValues values) {
        item.setName(values.name());
        item.setDescription(values.description());
        item.setPrice(values.price());
        item.setAvailableQuantity(values.availableQuantity());
        item.setImageUrl(values.imageUrl());
    }

    private long valueOrZero(Long value) {
        return value == null ? 0L : value;
    }

    private record MerchItemValues(
            String name,
            String description,
            BigDecimal price,
            int availableQuantity,
            String imageUrl
    ) {
    }

    private record SaleLine(
            MerchItem item,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal lineTotal
    ) {
    }
}
