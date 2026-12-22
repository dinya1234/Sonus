package sonus.project.repository;

import sonus.project.entity.ConcertRole;
import sonus.project.entity.Guide;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GuideRepository extends JpaRepository<Guide, UUID> {

    Optional<Guide> findByRole(ConcertRole role);

    List<Guide> findAllByOrderByRoleAsc();
}
