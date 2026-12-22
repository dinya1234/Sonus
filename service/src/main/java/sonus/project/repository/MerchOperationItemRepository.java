package sonus.project.repository;

import sonus.project.entity.MerchOperationItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface MerchOperationItemRepository extends JpaRepository<MerchOperationItem, UUID> {

    List<MerchOperationItem> findByOperationId(UUID operationId);

    boolean existsByMerchItemId(UUID merchItemId);

    @Query("select item from MerchOperationItem item join fetch item.merchItem "
            + "where item.operation.id in :operationIds")
    List<MerchOperationItem> findByOperationIdInWithItem(
            @Param("operationIds") Collection<UUID> operationIds
    );

    @Query("select sum(item.quantity) from MerchOperationItem item "
            + "where item.operation.concert.id = :concertId")
    Long sumQuantityByConcertId(@Param("concertId") UUID concertId);
}
