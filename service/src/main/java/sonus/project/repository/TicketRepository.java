package sonus.project.repository;

import sonus.project.entity.Ticket;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TicketRepository extends JpaRepository<Ticket, UUID> {

    Optional<Ticket> findByConcertIdAndNumber(UUID concertId, String number);

    List<Ticket> findByConcertIdOrderByNumberAsc(UUID concertId);

    long countByConcertId(UUID concertId);

    long countByConcertIdAndUsedTrue(UUID concertId);

    @Query("""
            select new sonus.project.repository.UsageStats(
                count(ticket),
                coalesce(sum(case when ticket.used = true then 1 else 0 end), 0)
            )
              from Ticket ticket
             where ticket.concert.id = :concertId
            """)
    UsageStats usageByConcertId(@Param("concertId") UUID concertId);

    List<Ticket> findByConcertIdAndNumberIn(UUID concertId, Collection<String> numbers);

    List<Ticket> findByConcertIdAndQrCodeIn(UUID concertId, Collection<String> qrCodes);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select ticket
              from Ticket ticket
             where ticket.concert.id = :concertId
               and ticket.qrCode = :code
            """)
    Optional<Ticket> findForScanByQrCode(
            @Param("concertId") UUID concertId,
            @Param("code") String code
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select ticket
              from Ticket ticket
             where ticket.concert.id = :concertId
               and ticket.number = :code
            """)
    Optional<Ticket> findForScanByNumber(
            @Param("concertId") UUID concertId,
            @Param("code") String code
    );

    @Query(value = """
            select 1
              from (select pg_advisory_xact_lock(hashtextextended(:scope, 0))) locked
            """, nativeQuery = true)
    Integer lockImport(@Param("scope") String scope);
}
