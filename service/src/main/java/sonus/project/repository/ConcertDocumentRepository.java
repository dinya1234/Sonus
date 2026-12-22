package sonus.project.repository;

import sonus.project.entity.ConcertDocument;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConcertDocumentRepository extends JpaRepository<ConcertDocument, UUID> {

    List<ConcertDocument> findByConcertIdOrderBySortOrderAscIdAsc(UUID concertId);

    Optional<ConcertDocument> findByIdAndConcertId(UUID id, UUID concertId);

    List<ConcertDocument> findByConcertIdAndFileKeyIsNotNull(UUID concertId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select document
              from ConcertDocument document
             where document.id = :id
               and document.concert.id = :concertId
            """)
    Optional<ConcertDocument> findForUpdateByIdAndConcertId(
            @Param("id") UUID id,
            @Param("concertId") UUID concertId
    );

    @Query(value = """
            select 1
              from (select pg_advisory_xact_lock(hashtextextended(:scope, 0))) locked
            """, nativeQuery = true)
    Integer lockDocuments(@Param("scope") String scope);
}
