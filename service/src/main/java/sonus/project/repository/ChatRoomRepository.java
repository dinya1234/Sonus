package sonus.project.repository;

import sonus.project.entity.ChatRoom;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChatRoomRepository extends JpaRepository<ChatRoom, UUID> {

    Optional<ChatRoom> findByDirectKey(String directKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select room from ChatRoom room where room.id = :id")
    Optional<ChatRoom> findForUpdate(@Param("id") UUID id);

    @Modifying(flushAutomatically = true)
    @Query(value = """
            insert into chat_rooms (
                id, type, title, description, concert_id, created_by, direct_key, created_at, updated_at
            )
            values (
                :id, 'PRIVATE', null, null, null, :createdBy, :directKey, :now, :now
            )
            on conflict (direct_key) do nothing
            """, nativeQuery = true)
    int insertPrivateChatIfAbsent(
            @Param("id") UUID id,
            @Param("createdBy") UUID createdBy,
            @Param("directKey") String directKey,
            @Param("now") Instant now
    );

    List<ChatRoom> findByConcertId(UUID concertId);

    List<ChatRoom> findByCreatedById(UUID createdById);

    @EntityGraph(attributePaths = {"concert", "createdBy"})
    @Query(value = """
            select distinct room
              from ChatRoom room
              join ChatMember member on member.chat = room
             where member.user.id = :userId
             order by room.updatedAt desc, room.id desc
            """, countQuery = """
            select count(distinct room.id)
              from ChatRoom room
              join ChatMember member on member.chat = room
             where member.user.id = :userId
            """)
    Page<ChatRoom> findAllByMemberId(@Param("userId") UUID userId, Pageable pageable);

    @EntityGraph(attributePaths = {"concert", "createdBy"})
    @Query(value = """
            select room
              from ChatRoom room
             order by room.updatedAt desc, room.id desc
            """, countQuery = "select count(room) from ChatRoom room")
    Page<ChatRoom> findAllForListing(Pageable pageable);

    @EntityGraph(attributePaths = {"concert", "createdBy"})
    @Query(value = SEARCH_CHAT_QUERY, countQuery = SEARCH_CHAT_COUNT_QUERY)
    Page<ChatRoom> searchByMemberId(
            @Param("userId") UUID userId,
            @Param("pattern") String pattern,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"concert", "createdBy"})
    @Query(value = SEARCH_ALL_CHATS_QUERY, countQuery = SEARCH_ALL_CHATS_COUNT_QUERY)
    Page<ChatRoom> searchForListing(@Param("pattern") String pattern, Pageable pageable);

    String SEARCH_CHAT_QUERY = """
            select distinct room
              from ChatRoom room
              left join room.concert concert
             where exists (
                   select membership
                     from ChatMember membership
                    where membership.chat = room
                      and membership.user.id = :userId
                   )
               and (
                   lower(coalesce(room.title, '')) like :pattern escape '!'
                or lower(coalesce(room.description, '')) like :pattern escape '!'
                or lower(coalesce(concert.title, '')) like :pattern escape '!'
                or exists (
                      select participant
                        from ChatMember participant
                       where participant.chat = room
                         and (
                             lower(participant.user.firstName) like :pattern escape '!'
                          or lower(participant.user.lastName) like :pattern escape '!'
                          or lower(participant.user.email) like :pattern escape '!'
                         )
                   )
               )
             order by room.updatedAt desc, room.id desc
            """;

    String SEARCH_CHAT_COUNT_QUERY = """
            select count(distinct room.id)
              from ChatRoom room
              left join room.concert concert
             where exists (
                   select membership
                     from ChatMember membership
                    where membership.chat = room
                      and membership.user.id = :userId
                   )
               and (
                   lower(coalesce(room.title, '')) like :pattern escape '!'
                or lower(coalesce(room.description, '')) like :pattern escape '!'
                or lower(coalesce(concert.title, '')) like :pattern escape '!'
                or exists (
                      select participant
                        from ChatMember participant
                       where participant.chat = room
                         and (
                             lower(participant.user.firstName) like :pattern escape '!'
                          or lower(participant.user.lastName) like :pattern escape '!'
                          or lower(participant.user.email) like :pattern escape '!'
                         )
                   )
               )
            """;

    String SEARCH_ALL_CHATS_QUERY = """
            select distinct room
              from ChatRoom room
              left join room.concert concert
             where (
                   lower(coalesce(room.title, '')) like :pattern escape '!'
                or lower(coalesce(room.description, '')) like :pattern escape '!'
                or lower(coalesce(concert.title, '')) like :pattern escape '!'
                or exists (
                      select participant
                        from ChatMember participant
                       where participant.chat = room
                         and (
                             lower(participant.user.firstName) like :pattern escape '!'
                          or lower(participant.user.lastName) like :pattern escape '!'
                          or lower(participant.user.email) like :pattern escape '!'
                         )
                   )
               )
             order by room.updatedAt desc, room.id desc
            """;

    String SEARCH_ALL_CHATS_COUNT_QUERY = """
            select count(distinct room.id)
              from ChatRoom room
              left join room.concert concert
             where (
                   lower(coalesce(room.title, '')) like :pattern escape '!'
                or lower(coalesce(room.description, '')) like :pattern escape '!'
                or lower(coalesce(concert.title, '')) like :pattern escape '!'
                or exists (
                      select participant
                        from ChatMember participant
                       where participant.chat = room
                         and (
                             lower(participant.user.firstName) like :pattern escape '!'
                          or lower(participant.user.lastName) like :pattern escape '!'
                          or lower(participant.user.email) like :pattern escape '!'
                         )
                   )
               )
            """;
}
