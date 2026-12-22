package sonus.project.repository;

import sonus.project.entity.DeviceToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DeviceTokenRepository extends JpaRepository<DeviceToken, UUID> {

    Optional<DeviceToken> findByToken(String token);

    List<DeviceToken> findByUserId(UUID userId);

    Optional<DeviceToken> findByIdAndUserId(UUID id, UUID userId);

    @Query("select token from DeviceToken token where token.user.id in :userIds")
    List<DeviceToken> findByUserIdIn(@Param("userIds") Collection<UUID> userIds);
}
