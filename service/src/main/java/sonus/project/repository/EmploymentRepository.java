package sonus.project.repository;

import sonus.project.entity.ConcertRole;
import sonus.project.entity.Employment;
import sonus.project.entity.EmploymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EmploymentRepository extends JpaRepository<Employment, UUID> {

    List<Employment> findByConcertId(UUID concertId);

    List<Employment> findByConcertIdAndStatus(UUID concertId, EmploymentStatus status);

    List<Employment> findByUserId(UUID userId);

    List<Employment> findByUserIdAndStatus(UUID userId, EmploymentStatus status);

    Optional<Employment> findByUserIdAndConcertIdAndRole(UUID userId, UUID concertId, ConcertRole role);

    boolean existsByUserIdAndConcertIdAndStatus(UUID userId, UUID concertId, EmploymentStatus status);

    boolean existsByUserIdAndConcertIdAndRoleAndStatus(
            UUID userId,
            UUID concertId,
            ConcertRole role,
            EmploymentStatus status
    );

    boolean existsByUserIdAndConcertIdAndRoleInAndStatus(
            UUID userId,
            UUID concertId,
            Collection<ConcertRole> roles,
            EmploymentStatus status
    );

    boolean existsByUserIdAndConcertIdAndRole(UUID userId, UUID concertId, ConcertRole role);

    long countByConcertIdAndRole(UUID concertId, ConcertRole role);

    @Query(value = """
            select 1
              from (select pg_advisory_xact_lock(hashtextextended(:scope, 0))) locked
            """, nativeQuery = true)
    Integer lockAssignment(@Param("scope") String scope);
}
