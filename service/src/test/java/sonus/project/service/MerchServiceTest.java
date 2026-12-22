package sonus.project.service;

import sonus.project.dto.merch.MerchItemRequest;
import sonus.project.dto.merch.MerchItemResponse;
import sonus.project.dto.merch.MerchOperationResponse;
import sonus.project.dto.merch.MerchStatsResponse;
import sonus.project.dto.merch.SellMerchItemRequest;
import sonus.project.dto.merch.SellMerchRequest;
import sonus.project.entity.Concert;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.EmploymentStatus;
import sonus.project.entity.MerchItem;
import sonus.project.entity.MerchOperation;
import sonus.project.entity.MerchOperationItem;
import sonus.project.entity.User;
import sonus.project.exception.BadRequestException;
import sonus.project.exception.ConflictException;
import sonus.project.exception.NotFoundException;
import sonus.project.repository.ConcertRepository;
import sonus.project.repository.EmploymentRepository;
import sonus.project.repository.MerchItemRepository;
import sonus.project.repository.MerchOperationItemRepository;
import sonus.project.repository.MerchOperationRepository;
import sonus.project.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MerchServiceTest {

    @Mock
    private MerchItemRepository merchItemRepository;

    @Mock
    private MerchOperationRepository operationRepository;

    @Mock
    private MerchOperationItemRepository operationItemRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ConcertRepository concertRepository;

    @Mock
    private EmploymentRepository employmentRepository;

    private MerchService service;

    @BeforeEach
    void setUp() {
        ConcertAccessService accessService = new ConcertAccessService(
                userRepository,
                concertRepository,
                employmentRepository
        );
        service = new MerchService(
                merchItemRepository,
                operationRepository,
                operationItemRepository,
                accessService
        );
    }

    @Test
    void managerCreatesItemWithNormalizedValues() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        allowManagerOfConcert(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(new Concert()));
        when(merchItemRepository.save(any(MerchItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        MerchItemResponse response = service.createItem(
                actorId,
                concertId,
                new MerchItemRequest(
                        "  Футболка ",
                        "  чёрная  ",
                        new BigDecimal("1500.00"),
                        10,
                        "  https://cdn.example.com/tee.png "
                )
        );

        assertThat(response.name()).isEqualTo("Футболка");
        assertThat(response.description()).isEqualTo("чёрная");
        assertThat(response.price()).isEqualByComparingTo("1500.00");
        assertThat(response.availableQuantity()).isEqualTo(10);
        assertThat(response.imageUrl()).isEqualTo("https://cdn.example.com/tee.png");
    }

    @Test
    void createRejectsNegativeQuantity() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        allowManagerOfConcert(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(new Concert()));

        assertThatThrownBy(() -> service.createItem(
                actorId,
                concertId,
                new MerchItemRequest("Товар", null, BigDecimal.ONE, -1, null)
        )).isInstanceOfSatisfying(BadRequestException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("VALIDATION_ERROR"));

        verify(merchItemRepository, never()).save(any());
    }

    @Test
    void createRejectsPriceWithTooManyDecimals() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        allowManagerOfConcert(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(new Concert()));

        assertThatThrownBy(() -> service.createItem(
                actorId,
                concertId,
                new MerchItemRequest("Товар", null, new BigDecimal("1.234"), 1, null)
        )).isInstanceOfSatisfying(BadRequestException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("VALIDATION_ERROR"));
    }

    @Test
    void sellDeductsStockAndCreatesOperation() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        User seller = user(actorId);
        Concert concert = new Concert();
        MerchItem item = item(itemId, new BigDecimal("250.00"), 10);

        allowSeller(actorId, concertId, seller);
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert));
        when(merchItemRepository.findForUpdate(itemId, concertId)).thenReturn(Optional.of(item));
        when(operationRepository.saveAndFlush(any(MerchOperation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(operationItemRepository.save(any(MerchOperationItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        MerchOperationResponse response = service.sell(
                actorId,
                concertId,
                "sale-key-1",
                new SellMerchRequest(List.of(new SellMerchItemRequest(itemId, 3)))
        );

        assertThat(item.getAvailableQuantity()).isEqualTo(7);
        assertThat(response.totalAmount()).isEqualByComparingTo("750.00");
        assertThat(response.seller().id()).isEqualTo(actorId);
        assertThat(response.items()).hasSize(1);
        assertThat(response.items().getFirst().quantity()).isEqualTo(3);
        assertThat(response.items().getFirst().lineTotal()).isEqualByComparingTo("750.00");
        verify(operationRepository).saveAndFlush(any(MerchOperation.class));
        verify(operationItemRepository).save(any(MerchOperationItem.class));
    }

    @Test
    void sellMergesDuplicateLines() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        MerchItem item = item(itemId, new BigDecimal("100.00"), 5);

        allowSeller(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(new Concert()));
        when(merchItemRepository.findForUpdate(itemId, concertId)).thenReturn(Optional.of(item));
        when(operationRepository.saveAndFlush(any(MerchOperation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(operationItemRepository.save(any(MerchOperationItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        MerchOperationResponse response = service.sell(
                actorId,
                concertId,
                "sale-key-2",
                new SellMerchRequest(List.of(
                        new SellMerchItemRequest(itemId, 2),
                        new SellMerchItemRequest(itemId, 1)
                ))
        );

        assertThat(item.getAvailableQuantity()).isEqualTo(2);
        assertThat(response.items()).hasSize(1);
        assertThat(response.items().getFirst().quantity()).isEqualTo(3);
        assertThat(response.totalAmount()).isEqualByComparingTo("300.00");
    }

    @Test
    void sellRejectsInsufficientStockWithoutCreatingOperation() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        MerchItem item = item(itemId, new BigDecimal("100.00"), 2);

        allowSeller(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(new Concert()));
        when(merchItemRepository.findForUpdate(itemId, concertId)).thenReturn(Optional.of(item));

        assertThatThrownBy(() -> service.sell(
                actorId,
                concertId,
                "sale-key-3",
                new SellMerchRequest(List.of(new SellMerchItemRequest(itemId, 3)))
        )).isInstanceOfSatisfying(ConflictException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("MERCH_OUT_OF_STOCK"));

        assertThat(item.getAvailableQuantity()).isEqualTo(2);
        verify(operationRepository, never()).saveAndFlush(any());
    }

    @Test
    void sellRejectsItemFromAnotherConcert() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();

        allowSeller(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(new Concert()));
        when(merchItemRepository.findForUpdate(itemId, concertId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.sell(
                actorId,
                concertId,
                "sale-key-4",
                new SellMerchRequest(List.of(new SellMerchItemRequest(itemId, 1)))
        )).isInstanceOfSatisfying(NotFoundException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("MERCH_ITEM_NOT_FOUND"));

        verify(operationRepository, never()).saveAndFlush(any());
    }

    @Test
    void sellReplaysOperationForSameIdempotencyKey() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        User seller = user(actorId);
        SellMerchItemRequest line = new SellMerchItemRequest(itemId, 2);

        MerchOperation existing = operation(concertId, seller);
        existing.setIdempotencyKey("sale-key");
        existing.setRequestHash(MerchService.requestHash(actorId, List.of(line)));

        allowSeller(actorId, concertId, seller);
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(new Concert()));
        when(operationRepository.findByConcertIdAndIdempotencyKey(concertId, "sale-key"))
                .thenReturn(Optional.of(existing));
        when(operationItemRepository.findByOperationIdInWithItem(List.of(existing.getId())))
                .thenReturn(List.of());

        MerchOperationResponse response = service.sell(
                actorId,
                concertId,
                "sale-key",
                new SellMerchRequest(List.of(line))
        );

        assertThat(response.id()).isEqualTo(existing.getId());
        assertThat(response.totalAmount()).isEqualByComparingTo("100.00");
        verify(merchItemRepository, never()).findForUpdate(any(), any());
        verify(operationRepository, never()).saveAndFlush(any());
    }

    @Test
    void sellRejectsIdempotencyKeyReusedWithDifferentPayload() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        User seller = user(actorId);

        MerchOperation existing = operation(concertId, seller);
        existing.setIdempotencyKey("sale-key");
        existing.setRequestHash(MerchService.requestHash(
                actorId,
                List.of(new SellMerchItemRequest(itemId, 2))
        ));

        allowSeller(actorId, concertId, seller);
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(new Concert()));
        when(operationRepository.findByConcertIdAndIdempotencyKey(concertId, "sale-key"))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.sell(
                actorId,
                concertId,
                "sale-key",
                new SellMerchRequest(List.of(new SellMerchItemRequest(itemId, 3)))
        )).isInstanceOfSatisfying(ConflictException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("IDEMPOTENCY_KEY_REUSED"));

        verify(merchItemRepository, never()).findForUpdate(any(), any());
        verify(operationRepository, never()).saveAndFlush(any());
    }

    @Test
    void sellRequiresIdempotencyKey() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();

        allowSeller(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(new Concert()));

        assertThatThrownBy(() -> service.sell(
                actorId,
                concertId,
                "   ",
                new SellMerchRequest(List.of(new SellMerchItemRequest(itemId, 1)))
        )).isInstanceOfSatisfying(BadRequestException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("VALIDATION_ERROR"));

        verify(operationRepository, never()).saveAndFlush(any());
    }

    @Test
    void sellerSeesOnlyOwnOperations() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        MerchOperation own = operation(concertId, user(actorId));

        allowSeller(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(new Concert()));
        when(employmentRepository.existsByUserIdAndConcertIdAndRoleInAndStatus(
                actorId,
                concertId,
                List.of(ConcertRole.CONCERT_ADMIN, ConcertRole.MANAGER),
                EmploymentStatus.ACTIVE
        )).thenReturn(false);
        when(operationRepository.findByConcertIdAndSellerIdOrderByCreatedAtDesc(concertId, actorId))
                .thenReturn(List.of(own));
        when(operationItemRepository.findByOperationIdInWithItem(List.of(own.getId())))
                .thenReturn(List.of());

        List<MerchOperationResponse> response = service.listOperations(actorId, concertId);

        assertThat(response).hasSize(1);
        verify(operationRepository, never()).findByConcertIdOrderByCreatedAtDesc(concertId);
    }

    @Test
    void concertAdminSeesAllOperationsOfConcert() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        MerchOperation operation = operation(concertId, user(UUID.randomUUID()));

        allowSeller(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(new Concert()));
        when(employmentRepository.existsByUserIdAndConcertIdAndRoleInAndStatus(
                actorId,
                concertId,
                List.of(ConcertRole.CONCERT_ADMIN, ConcertRole.MANAGER),
                EmploymentStatus.ACTIVE
        )).thenReturn(true);
        when(operationRepository.findByConcertIdOrderByCreatedAtDesc(concertId))
                .thenReturn(List.of(operation));
        when(operationItemRepository.findByOperationIdInWithItem(List.of(operation.getId())))
                .thenReturn(List.of());

        List<MerchOperationResponse> response = service.listOperations(actorId, concertId);

        assertThat(response).hasSize(1);
        verify(operationRepository).findByConcertIdOrderByCreatedAtDesc(concertId);
    }

    @Test
    void statsAggregatesSoldRemainingAndRevenue() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();

        allowSeller(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(new Concert()));
        when(merchItemRepository.countByConcertId(concertId)).thenReturn(3L);
        when(merchItemRepository.sumAvailableQuantityByConcertId(concertId)).thenReturn(17L);
        when(operationItemRepository.sumQuantityByConcertId(concertId)).thenReturn(5L);
        when(operationRepository.countByConcertId(concertId)).thenReturn(2L);
        when(operationRepository.sumTotalAmountByConcertId(concertId))
                .thenReturn(new BigDecimal("1250.00"));

        MerchStatsResponse response = service.stats(actorId, concertId);

        assertThat(response.itemsTotal()).isEqualTo(3);
        assertThat(response.itemsSold()).isEqualTo(5);
        assertThat(response.itemsRemaining()).isEqualTo(17);
        assertThat(response.operationsCount()).isEqualTo(2);
        assertThat(response.revenue()).isEqualByComparingTo("1250.00");
    }

    @Test
    void deletingSoldItemIsRejected() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();

        allowManagerOfConcert(actorId, concertId, user(actorId));
        when(merchItemRepository.findByIdAndConcertId(itemId, concertId))
                .thenReturn(Optional.of(item(itemId, BigDecimal.ONE, 1)));
        when(operationItemRepository.existsByMerchItemId(itemId)).thenReturn(true);

        assertThatThrownBy(() -> service.deleteItem(actorId, concertId, itemId))
                .isInstanceOfSatisfying(ConflictException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("MERCH_ITEM_IN_USE"));

        verify(merchItemRepository).findForUpdate(itemId, concertId);
        verify(merchItemRepository, never()).delete(any(MerchItem.class));
    }

    private void allowSeller(UUID actorId, UUID concertId, User user) {
        when(userRepository.findById(actorId)).thenReturn(Optional.of(user));
        when(employmentRepository.existsByUserIdAndConcertIdAndStatus(
                actorId,
                concertId,
                EmploymentStatus.ACTIVE
        )).thenReturn(true);
        when(employmentRepository.existsByUserIdAndConcertIdAndRoleInAndStatus(
                actorId,
                concertId,
                List.of(ConcertRole.MERCH, ConcertRole.CONCERT_ADMIN, ConcertRole.MANAGER),
                EmploymentStatus.ACTIVE
        )).thenReturn(true);
    }

    private void allowManagerOfConcert(UUID actorId, UUID concertId, User user) {
        when(userRepository.findById(actorId)).thenReturn(Optional.of(user));
        when(employmentRepository.existsByUserIdAndConcertIdAndStatus(
                actorId,
                concertId,
                EmploymentStatus.ACTIVE
        )).thenReturn(true);
        when(employmentRepository.existsByUserIdAndConcertIdAndRoleAndStatus(
                actorId,
                concertId,
                ConcertRole.MANAGER,
                EmploymentStatus.ACTIVE
        )).thenReturn(true);
    }

    private User user(UUID id) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", id);
        user.setEmail("user@example.com");
        user.setFirstName("Ivan");
        user.setLastName("Petrov");
        return user;
    }

    private MerchItem item(UUID id, BigDecimal price, int quantity) {
        MerchItem item = new MerchItem();
        ReflectionTestUtils.setField(item, "id", id);
        item.setName("Товар");
        item.setPrice(price);
        item.setAvailableQuantity(quantity);
        return item;
    }

    private MerchOperation operation(UUID concertId, User seller) {
        MerchOperation operation = new MerchOperation();
        ReflectionTestUtils.setField(operation, "id", UUID.randomUUID());
        Concert concert = new Concert();
        ReflectionTestUtils.setField(concert, "id", concertId);
        operation.setConcert(concert);
        operation.setSeller(seller);
        operation.setTotalAmount(new BigDecimal("100.00"));
        return operation;
    }
}
