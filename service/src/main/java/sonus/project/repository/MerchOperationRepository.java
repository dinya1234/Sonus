package sonus.project.repository;

import sonus.project.entity.MerchOperation;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MerchOperationRepository extends JpaRepository<MerchOperation, UUID> {

    @EntityGraph(attributePaths = "seller")
    List<MerchOperation> findByConcertIdOrderByCreatedAtDesc(UUID concertId);

    @EntityGraph(attributePaths = "seller")
    List<MerchOperation> findByConcertIdAndSellerIdOrderByCreatedAtDesc(
            UUID concertId,
            UUID sellerId
    );

    List<MerchOperation> findBySellerIdOrderByCreatedAtDesc(UUID sellerId);

    @EntityGraph(attributePaths = "seller")
    Optional<MerchOperation> findByConcertIdAndIdempotencyKey(
            UUID concertId,
            String idempotencyKey
    );

    @Query(value = """
            select 1
              from (select pg_advisory_xact_lock(hashtextextended(:scope, 0))) locked
            """, nativeQuery = true)
    Integer lockIdempotencyKey(@Param("scope") String scope);

    long countByConcertId(UUID concertId);

    @Query("select sum(operation.totalAmount) from MerchOperation operation "
            + "where operation.concert.id = :concertId")
    BigDecimal sumTotalAmountByConcertId(@Param("concertId") UUID concertId);
}
