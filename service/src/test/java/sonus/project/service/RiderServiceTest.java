package sonus.project.service;

import sonus.project.dto.rider.PurchaseRiderItemRequest;
import sonus.project.dto.rider.RiderItemRequest;
import sonus.project.dto.rider.RiderItemResponse;
import sonus.project.dto.rider.RiderResponse;
import sonus.project.entity.Concert;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.EmploymentStatus;
import sonus.project.entity.Rider;
import sonus.project.entity.RiderItem;
import sonus.project.entity.RiderStatus;
import sonus.project.entity.User;
import sonus.project.exception.ConflictException;
import sonus.project.exception.NotFoundException;
import sonus.project.repository.ConcertRepository;
import sonus.project.repository.EmploymentRepository;
import sonus.project.repository.RiderItemRepository;
import sonus.project.repository.RiderRepository;
import sonus.project.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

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
class RiderServiceTest {

    @Mock
    private RiderRepository riderRepository;

    @Mock
    private RiderItemRepository riderItemRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ConcertRepository concertRepository;

    @Mock
    private EmploymentRepository employmentRepository;

    private RiderService service;

    @BeforeEach
    void setUp() {
        ConcertAccessService accessService = new ConcertAccessService(
                userRepository,
                concertRepository,
                employmentRepository
        );
        service = new RiderService(riderRepository, riderItemRepository, accessService);
    }

    @Test
    void managerCreatesRiderLazilyOnFirstItem() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        User actor = user(actorId);
        Concert concert = concert(concertId);
        allowManagerOfConcert(actorId, concertId, actor);
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert));
        when(riderRepository.findForUpdateByConcertId(concertId)).thenReturn(Optional.empty());
        when(riderRepository.save(any(Rider.class)))
                .thenAnswer(invocation -> withId(invocation.getArgument(0)));
        when(riderItemRepository.save(any(RiderItem.class)))
                .thenAnswer(invocation -> withId(invocation.getArgument(0)));

        RiderItemResponse response = service.addItem(
                actorId,
                concertId,
                new RiderItemRequest("  Вода ", "  без газа ", 24, "  бутылка ")
        );

        assertThat(response.name()).isEqualTo("Вода");
        assertThat(response.description()).isEqualTo("без газа");
        assertThat(response.quantity()).isEqualTo(24);
        assertThat(response.unit()).isEqualTo("бутылка");
        assertThat(response.purchased()).isFalse();
        assertThat(response.id()).isNotNull();

        verify(riderRepository).lockCreation("rider-create:" + concertId);
        verify(riderRepository).save(any(Rider.class));
        verify(riderItemRepository).save(any(RiderItem.class));
    }

    @Test
    void managerCannotAddItemToConfirmedRider() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        allowManagerOfConcert(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert(concertId)));
        when(riderRepository.findForUpdateByConcertId(concertId))
                .thenReturn(Optional.of(rider(concertId, RiderStatus.CONFIRMED)));

        assertThatThrownBy(() -> service.addItem(
                actorId,
                concertId,
                new RiderItemRequest("Вода", null, 1, null)
        )).isInstanceOfSatisfying(ConflictException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("RIDER_NOT_EDITABLE"));

        verify(riderItemRepository, never()).save(any());
    }

    @Test
    void getReturnsNotFoundWhenRiderWasNotCreated() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        allowViewer(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert(concertId)));
        when(riderRepository.findByConcertId(concertId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(actorId, concertId))
                .isInstanceOfSatisfying(NotFoundException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("RIDER_NOT_FOUND"));
    }

    @Test
    void getReturnsItemsAndConfirmationInfo() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        User manager = user(UUID.randomUUID());
        Rider rider = rider(concertId, RiderStatus.CONFIRMED);
        rider.setConfirmedBy(manager);
        allowViewer(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert(concertId)));
        when(riderRepository.findByConcertId(concertId)).thenReturn(Optional.of(rider));
        when(riderItemRepository.findByRiderIdOrderByNameAsc(rider.getId()))
                .thenReturn(List.of(item(rider, "Вода", 2)));

        RiderResponse response = service.get(actorId, concertId);

        assertThat(response.status()).isEqualTo(RiderStatus.CONFIRMED);
        assertThat(response.concertId()).isEqualTo(concertId);
        assertThat(response.confirmedBy().id()).isEqualTo(manager.getId());
        assertThat(response.items()).hasSize(1);
        assertThat(response.items().getFirst().name()).isEqualTo("Вода");
    }

    @Test
    void managerUpdatesItemWhileDraft() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        Rider rider = rider(concertId, RiderStatus.DRAFT);
        RiderItem item = item(rider, "Вода", 2);
        allowManagerOfConcert(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert(concertId)));
        when(riderRepository.findForUpdateByConcertId(concertId)).thenReturn(Optional.of(rider));
        when(riderItemRepository.findByIdAndRiderId(item.getId(), rider.getId()))
                .thenReturn(Optional.of(item));

        RiderItemResponse response = service.updateItem(
                actorId,
                concertId,
                item.getId(),
                new RiderItemRequest("Сок", "яблочный", 5, "л")
        );

        assertThat(response.name()).isEqualTo("Сок");
        assertThat(response.description()).isEqualTo("яблочный");
        assertThat(response.quantity()).isEqualTo(5);
        assertThat(response.unit()).isEqualTo("л");
        assertThat(item.getName()).isEqualTo("Сок");
    }

    @Test
    void managerDeletesItemWhileDraft() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        Rider rider = rider(concertId, RiderStatus.DRAFT);
        RiderItem item = item(rider, "Вода", 2);
        allowManagerOfConcert(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert(concertId)));
        when(riderRepository.findForUpdateByConcertId(concertId)).thenReturn(Optional.of(rider));
        when(riderItemRepository.findByIdAndRiderId(item.getId(), rider.getId()))
                .thenReturn(Optional.of(item));

        service.deleteItem(actorId, concertId, item.getId());

        verify(riderItemRepository).delete(item);
    }

    @Test
    void itemFromAnotherRiderIsNotFound() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        Rider rider = rider(concertId, RiderStatus.DRAFT);
        UUID itemId = UUID.randomUUID();
        allowManagerOfConcert(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert(concertId)));
        when(riderRepository.findForUpdateByConcertId(concertId)).thenReturn(Optional.of(rider));
        when(riderItemRepository.findByIdAndRiderId(itemId, rider.getId()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteItem(actorId, concertId, itemId))
                .isInstanceOfSatisfying(NotFoundException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("RIDER_ITEM_NOT_FOUND"));
    }

    @Test
    void confirmRejectsEmptyRider() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        Rider rider = rider(concertId, RiderStatus.DRAFT);
        allowManagerOfConcert(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert(concertId)));
        when(riderRepository.findForUpdateByConcertId(concertId)).thenReturn(Optional.of(rider));
        when(riderItemRepository.countByRiderId(rider.getId())).thenReturn(0L);

        assertThatThrownBy(() -> service.confirm(actorId, concertId))
                .isInstanceOfSatisfying(ConflictException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("RIDER_EMPTY"));
    }

    @Test
    void confirmMarksRiderAsConfirmed() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        User actor = user(actorId);
        Rider rider = rider(concertId, RiderStatus.DRAFT);
        allowManagerOfConcert(actorId, concertId, actor);
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert(concertId)));
        when(riderRepository.findForUpdateByConcertId(concertId)).thenReturn(Optional.of(rider));
        when(riderItemRepository.countByRiderId(rider.getId())).thenReturn(2L);
        when(riderRepository.save(any(Rider.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RiderResponse response = service.confirm(actorId, concertId);

        assertThat(response.status()).isEqualTo(RiderStatus.CONFIRMED);
        assertThat(response.confirmedBy().id()).isEqualTo(actorId);
        assertThat(response.confirmedAt()).isNotNull();
    }

    @Test
    void repeatedConfirmationIsRejected() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        Rider rider = rider(concertId, RiderStatus.CONFIRMED);
        allowManagerOfConcert(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert(concertId)));
        when(riderRepository.findForUpdateByConcertId(concertId)).thenReturn(Optional.of(rider));

        assertThatThrownBy(() -> service.confirm(actorId, concertId))
                .isInstanceOfSatisfying(ConflictException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("RIDER_ALREADY_CONFIRMED"));
    }

    @Test
    void purchaseBeforeConfirmationIsRejected() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        Rider rider = rider(concertId, RiderStatus.DRAFT);
        allowViewer(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert(concertId)));
        when(riderRepository.findForUpdateByConcertId(concertId)).thenReturn(Optional.of(rider));

        assertThatThrownBy(() -> service.setPurchased(
                actorId,
                concertId,
                UUID.randomUUID(),
                new PurchaseRiderItemRequest(true)
        )).isInstanceOfSatisfying(ConflictException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("RIDER_NOT_CONFIRMED"));
    }

    @Test
    void concertAdminMarksAndUnmarksItemAsPurchased() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        Rider rider = rider(concertId, RiderStatus.CONFIRMED);
        RiderItem item = item(rider, "Вода", 2);
        allowViewer(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert(concertId)));
        when(riderRepository.findForUpdateByConcertId(concertId)).thenReturn(Optional.of(rider));
        when(riderItemRepository.findByIdAndRiderId(item.getId(), rider.getId()))
                .thenReturn(Optional.of(item));

        RiderItemResponse purchased = service.setPurchased(
                actorId,
                concertId,
                item.getId(),
                new PurchaseRiderItemRequest(true)
        );
        assertThat(purchased.purchased()).isTrue();
        assertThat(purchased.purchasedBy().id()).isEqualTo(actorId);
        assertThat(purchased.purchasedAt()).isNotNull();

        RiderItemResponse unpurchased = service.setPurchased(
                actorId,
                concertId,
                item.getId(),
                new PurchaseRiderItemRequest(false)
        );
        assertThat(unpurchased.purchased()).isFalse();
        assertThat(unpurchased.purchasedBy()).isNull();
        assertThat(unpurchased.purchasedAt()).isNull();
    }

    @Test
    void completeRejectsRiderWithUnpurchasedItems() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        Rider rider = rider(concertId, RiderStatus.CONFIRMED);
        allowManagerOfConcert(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert(concertId)));
        when(riderRepository.findForUpdateByConcertId(concertId)).thenReturn(Optional.of(rider));
        when(riderItemRepository.countByRiderId(rider.getId())).thenReturn(2L);
        when(riderItemRepository.countByRiderIdAndPurchasedTrue(rider.getId())).thenReturn(1L);

        assertThatThrownBy(() -> service.complete(actorId, concertId))
                .isInstanceOfSatisfying(ConflictException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("RIDER_NOT_FULLY_PURCHASED"));

        assertThat(rider.getStatus()).isEqualTo(RiderStatus.CONFIRMED);
        verify(riderRepository, never()).save(any());
    }

    @Test
    void completeRejectsDraftRider() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        allowManagerOfConcert(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert(concertId)));
        when(riderRepository.findForUpdateByConcertId(concertId))
                .thenReturn(Optional.of(rider(concertId, RiderStatus.DRAFT)));

        assertThatThrownBy(() -> service.complete(actorId, concertId))
                .isInstanceOfSatisfying(ConflictException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("RIDER_NOT_CONFIRMED"));
    }

    @Test
    void completeMarksFullyPurchasedRiderAsCompleted() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        Rider rider = rider(concertId, RiderStatus.CONFIRMED);
        allowManagerOfConcert(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert(concertId)));
        when(riderRepository.findForUpdateByConcertId(concertId)).thenReturn(Optional.of(rider));
        when(riderItemRepository.countByRiderId(rider.getId())).thenReturn(2L);
        when(riderItemRepository.countByRiderIdAndPurchasedTrue(rider.getId())).thenReturn(2L);
        when(riderRepository.save(any(Rider.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RiderResponse response = service.complete(actorId, concertId);

        assertThat(response.status()).isEqualTo(RiderStatus.COMPLETED);
        assertThat(rider.getStatus()).isEqualTo(RiderStatus.COMPLETED);
        verify(riderRepository).findForUpdateByConcertId(concertId);
        verify(riderRepository, never()).findByConcertId(concertId);
    }

    @Test
    void repeatedCompletionIsRejected() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        allowManagerOfConcert(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert(concertId)));
        when(riderRepository.findForUpdateByConcertId(concertId))
                .thenReturn(Optional.of(rider(concertId, RiderStatus.COMPLETED)));

        assertThatThrownBy(() -> service.complete(actorId, concertId))
                .isInstanceOfSatisfying(ConflictException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("RIDER_ALREADY_COMPLETED"));
    }

    @Test
    void purchaseOnCompletedRiderIsRejected() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        Rider rider = rider(concertId, RiderStatus.COMPLETED);
        allowViewer(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert(concertId)));
        when(riderRepository.findForUpdateByConcertId(concertId)).thenReturn(Optional.of(rider));

        assertThatThrownBy(() -> service.setPurchased(
                actorId,
                concertId,
                UUID.randomUUID(),
                new PurchaseRiderItemRequest(false)
        )).isInstanceOfSatisfying(ConflictException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("RIDER_COMPLETED"));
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

    private void allowViewer(UUID actorId, UUID concertId, User user) {
        when(userRepository.findById(actorId)).thenReturn(Optional.of(user));
        when(employmentRepository.existsByUserIdAndConcertIdAndStatus(
                actorId,
                concertId,
                EmploymentStatus.ACTIVE
        )).thenReturn(true);
        when(employmentRepository.existsByUserIdAndConcertIdAndRoleInAndStatus(
                actorId,
                concertId,
                List.of(ConcertRole.CONCERT_ADMIN, ConcertRole.MANAGER),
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

    private Concert concert(UUID id) {
        Concert concert = new Concert();
        ReflectionTestUtils.setField(concert, "id", id);
        concert.setTitle("Концерт");
        concert.setCity("Москва");
        concert.setVenue("Площадка");
        return concert;
    }

    private Rider rider(UUID concertId, RiderStatus status) {
        Rider rider = new Rider();
        ReflectionTestUtils.setField(rider, "id", UUID.randomUUID());
        rider.setConcert(concert(concertId));
        rider.setStatus(status);
        rider.setCreatedBy(user(UUID.randomUUID()));
        return rider;
    }

    private RiderItem item(Rider rider, String name, int quantity) {
        RiderItem item = new RiderItem();
        ReflectionTestUtils.setField(item, "id", UUID.randomUUID());
        item.setRider(rider);
        item.setName(name);
        item.setQuantity(quantity);
        return item;
    }

    private <T> T withId(T entity) {
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        return entity;
    }
}
