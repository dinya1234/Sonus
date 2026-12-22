package sonus.project.repository;

import sonus.project.entity.MerchItem;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MerchItemRepository extends JpaRepository<MerchItem, UUID> {

    List<MerchItem> findByConcertIdOrderByNameAsc(UUID concertId);

    Optional<MerchItem> findByIdAndConcertId(UUID id, UUID concertId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select item from MerchItem item where item.id = :id and item.concert.id = :concertId")
    Optional<MerchItem> findForUpdate(@Param("id") UUID id, @Param("concertId") UUID concertId);

    long countByConcertId(UUID concertId);

    @Query("select sum(item.availableQuantity) from MerchItem item where item.concert.id = :concertId")
    Long sumAvailableQuantityByConcertId(@Param("concertId") UUID concertId);
}
