package sonus.project.repository;

import sonus.project.entity.ChatMember;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChatMemberRepository extends JpaRepository<ChatMember, UUID> {

    @EntityGraph(attributePaths = "user")
    List<ChatMember> findByChatId(UUID chatId);

    @EntityGraph(attributePaths = "user")
    List<ChatMember> findByChatIdIn(Collection<UUID> chatIds);

    List<ChatMember> findByUserId(UUID userId);

    Optional<ChatMember> findByChatIdAndUserId(UUID chatId, UUID userId);

    boolean existsByChatIdAndUserId(UUID chatId, UUID userId);

    @Query("select membership.chat.id from ChatMember membership where membership.user.id = :userId")
    List<UUID> findChatIdsByUserId(@Param("userId") UUID userId);
}
