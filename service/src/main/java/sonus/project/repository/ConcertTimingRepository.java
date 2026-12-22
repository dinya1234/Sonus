package sonus.project.repository;

import sonus.project.entity.ConcertTiming;
import sonus.project.entity.TimingType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConcertTimingRepository extends JpaRepository<ConcertTiming, UUID> {

    List<ConcertTiming> findByConcertIdOrderBySortOrderAsc(UUID concertId);

    Optional<ConcertTiming> findByIdAndConcertId(UUID id, UUID concertId);

    Optional<ConcertTiming> findFirstByConcertIdAndTypeOrderByStartsAtAsc(
            UUID concertId,
            TimingType type
    );

    boolean existsByConcertIdAndType(UUID concertId, TimingType type);

    boolean existsByConcertIdAndTypeAndIdNot(UUID concertId, TimingType type, UUID id);
}
