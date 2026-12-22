package sonus.project.repository;

import sonus.project.entity.Concert;
import sonus.project.entity.ConcertStatus;
import sonus.project.entity.EmploymentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConcertRepository extends JpaRepository<Concert, UUID> {

    List<Concert> findByStatusOrderByStartsAtAsc(ConcertStatus status);

    List<Concert> findByCreatedByIdOrderByStartsAtDesc(UUID createdById);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select concert from Concert concert where concert.id = :id")
    Optional<Concert> findForUpdate(@Param("id") UUID id);

    @EntityGraph(attributePaths = "createdBy")
    @Query(value = """
            select c
              from Concert c
             order by case when c.startsAt < :now then 1 else 0 end asc,
                      case when c.startsAt >= :now then c.startsAt end asc,
                      case when c.startsAt < :now then c.startsAt end desc,
                      c.id asc
            """, countQuery = "select count(c) from Concert c")
    Page<Concert> findAllForListing(@Param("now") Instant now, Pageable pageable);

    @EntityGraph(attributePaths = "createdBy")
    @Query(value = """
            select c
              from Concert c
             where exists (
                 select e.id
                   from Employment e
                  where e.concert = c
                    and e.user.id = :userId
                    and e.status = :status
             )
             order by case when c.startsAt < :now then 1 else 0 end asc,
                      case when c.startsAt >= :now then c.startsAt end asc,
                      case when c.startsAt < :now then c.startsAt end desc,
                      c.id asc
            """, countQuery = """
            select count(c)
              from Concert c
             where exists (
                 select e.id
                   from Employment e
                  where e.concert = c
                    and e.user.id = :userId
                    and e.status = :status
             )
            """)
    Page<Concert> findVisibleForUser(
            @Param("userId") UUID userId,
            @Param("status") EmploymentStatus status,
            @Param("now") Instant now,
            Pageable pageable
    );
}
