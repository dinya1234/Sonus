package sonus.project.repository;

import sonus.project.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByAdminTrue();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select user from User user where user.id = :id")
    Optional<User> findForUpdate(@Param("id") UUID id);

    List<User> findAllByOrderByLastNameAscFirstNameAsc();

    Page<User> findByBlockedFalseOrderByLastNameAscFirstNameAsc(Pageable pageable);

    @Query("""
            select user
              from User user
             where user.blocked = false
               and (lower(user.email) like :pattern escape '\\'
                    or lower(user.firstName) like :pattern escape '\\'
                    or lower(user.lastName) like :pattern escape '\\')
             order by user.lastName asc, user.firstName asc
            """)
    Page<User> searchActive(@Param("pattern") String pattern, Pageable pageable);
}
