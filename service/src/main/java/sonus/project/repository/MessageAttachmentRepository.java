package sonus.project.repository;

import sonus.project.entity.MessageAttachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MessageAttachmentRepository extends JpaRepository<MessageAttachment, UUID> {

    List<MessageAttachment> findByMessageId(UUID messageId);

    List<MessageAttachment> findByMessageIdInOrderByCreatedAtAscIdAsc(
            Collection<UUID> messageIds
    );

    Optional<MessageAttachment> findByIdAndMessageChatId(UUID id, UUID chatId);

    @Query("""
            select attachment
              from MessageAttachment attachment
             where attachment.message.chat.id = :chatId
            """)
    List<MessageAttachment> findByMessageChatId(@Param("chatId") UUID chatId);
}
