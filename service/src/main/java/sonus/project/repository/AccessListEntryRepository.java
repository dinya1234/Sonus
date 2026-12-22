package sonus.project.repository;

import sonus.project.entity.AccessListEntry;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccessListEntryRepository extends JpaRepository<AccessListEntry, UUID> {

    List<AccessListEntry> findByConcertIdOrderByFullNameAsc(UUID concertId);

    List<AccessListEntry> findByConcertIdOrderByUsedAscFullNameAsc(UUID concertId);

    Optional<AccessListEntry> findByIdAndConcertId(UUID id, UUID concertId);

    long countByConcertId(UUID concertId);

    long countByConcertIdAndUsedTrue(UUID concertId);

    @Query("""
            select new sonus.project.repository.UsageStats(
                count(entry),
                coalesce(sum(case when entry.used = true then 1 else 0 end), 0)
            )
              from AccessListEntry entry
             where entry.concert.id = :concertId
            """)
    UsageStats usageByConcertId(@Param("concertId") UUID concertId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select entry
              from AccessListEntry entry
             where entry.id = :entryId
               and entry.concert.id = :concertId
            """)
    Optional<AccessListEntry> findForCheck(
            @Param("entryId") UUID entryId,
            @Param("concertId") UUID concertId
    );
}
