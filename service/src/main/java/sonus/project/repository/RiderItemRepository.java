package sonus.project.repository;

import sonus.project.entity.RiderItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RiderItemRepository extends JpaRepository<RiderItem, UUID> {

    @EntityGraph(attributePaths = "purchasedBy")
    List<RiderItem> findByRiderIdOrderByNameAsc(UUID riderId);

    @EntityGraph(attributePaths = "purchasedBy")
    Optional<RiderItem> findByIdAndRiderId(UUID id, UUID riderId);

    long countByRiderId(UUID riderId);

    long countByRiderIdAndPurchasedTrue(UUID riderId);
}
