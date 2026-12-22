package sonus.project.repository;

import sonus.project.entity.Rider;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface RiderRepository extends JpaRepository<Rider, UUID> {

    @EntityGraph(attributePaths = {"concert", "createdBy", "confirmedBy"})
    Optional<Rider> findByConcertId(UUID concertId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select rider from Rider rider where rider.concert.id = :concertId")
    Optional<Rider> findForUpdateByConcertId(@Param("concertId") UUID concertId);

    boolean existsByConcertId(UUID concertId);

    @Query(value = """
            select 1
              from (select pg_advisory_xact_lock(hashtextextended(:scope, 0))) locked
            """, nativeQuery = true)
    Integer lockCreation(@Param("scope") String scope);
}
