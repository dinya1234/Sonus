package sonus.project.repository;

import sonus.project.entity.Message;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MessageRepository extends JpaRepository<Message, UUID> {

    @EntityGraph(attributePaths = "sender")
    Page<Message> findByChatIdOrderByCreatedAtDescIdDesc(UUID chatId, Pageable pageable);

    Optional<Message> findByIdAndChatId(UUID id, UUID chatId);

    @EntityGraph(attributePaths = "sender")
    Optional<Message> findTopByChatIdOrderByCreatedAtDescIdDesc(UUID chatId);

    @EntityGraph(attributePaths = "sender")
    List<Message> findAllByIdIn(Collection<UUID> ids);

    @Query(value = """
            select distinct on (chat_id) id
              from messages
             where chat_id in (:chatIds)
             order by chat_id, created_at desc, id desc
            """, nativeQuery = true)
    List<UUID> findLastMessageIds(@Param("chatIds") Collection<UUID> chatIds);

    @Query("""
            select message.chat.id as chatId, count(message) as unreadCount
              from Message message, ChatMember member
             where member.chat.id = message.chat.id
               and member.user.id = :userId
               and message.chat.id in :chatIds
               and message.sender.id <> :userId
               and (member.lastReadAt is null or message.createdAt > member.lastReadAt)
             group by message.chat.id
            """)
    List<UnreadCount> countUnreadByChatIds(
            @Param("chatIds") Collection<UUID> chatIds,
            @Param("userId") UUID userId
    );

    @EntityGraph(attributePaths = "sender")
    @Query("""
            select message
              from Message message
             where lower(message.text) like :pattern escape '!'
               and exists (
                     select membership
                       from ChatMember membership
                      where membership.chat = message.chat
                        and membership.user.id = :userId
                   )
             order by message.createdAt desc, message.id desc
            """)
    Page<Message> searchMine(
            @Param("pattern") String pattern,
            @Param("userId") UUID userId,
            Pageable pageable
    );

    @EntityGraph(attributePaths = "sender")
    @Query("""
            select message
              from Message message
             where message.chat.id = :chatId
               and lower(message.text) like :pattern escape '!'
               and exists (
                     select membership
                       from ChatMember membership
                      where membership.chat = message.chat
                        and membership.user.id = :userId
                   )
             order by message.createdAt desc, message.id desc
            """)
    Page<Message> searchMineInChat(
            @Param("pattern") String pattern,
            @Param("userId") UUID userId,
            @Param("chatId") UUID chatId,
            Pageable pageable
    );

    @EntityGraph(attributePaths = "sender")
    @Query("""
            select message
              from Message message
             where lower(message.text) like :pattern escape '!'
             order by message.createdAt desc, message.id desc
            """)
    Page<Message> searchAll(@Param("pattern") String pattern, Pageable pageable);

    @EntityGraph(attributePaths = "sender")
    @Query("""
            select message
              from Message message
             where message.chat.id = :chatId
               and lower(message.text) like :pattern escape '!'
             order by message.createdAt desc, message.id desc
            """)
    Page<Message> searchAllInChat(
            @Param("pattern") String pattern,
            @Param("chatId") UUID chatId,
            Pageable pageable
    );

    interface UnreadCount {
        UUID getChatId();

        long getUnreadCount();
    }
}
