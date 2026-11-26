package com.example.blogai.chat;

import com.example.blogai.chat.entity.Message;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MessageRepository extends JpaRepository<Message, UUID> {
    @Query("""
    SELECT m FROM Message m
    WHERE m.conversation.id = :convId
    ORDER BY m.createdAt DESC
    LIMIT 1
""")
    Optional<Message> findLastMessage(@Param("convId") UUID convId);

    /**
     * Messages from the other participant that this user hasn't read. Uses is_read, which
     * markAsRead maintains; the old version compared against ConversationParticipant.lastReadAt,
     * which nothing ever wrote, so it always returned 0 (audit M-3).
     */
    @Query("""
    SELECT COUNT(m) FROM Message m
    WHERE m.conversation.id = :convId
    AND m.sender.id <> :userId
    AND m.isRead = false
""")
    int countUnread(@Param("convId") UUID convId, @Param("userId") UUID userId);

    @Query("SELECT m FROM Message m WHERE m.conversation.id = :convId ORDER BY m.createdAt ASC")
    List<Message> findByConversationId(@Param("convId") UUID convId);

    @Modifying
    @Query("UPDATE Message m SET m.isRead = true WHERE m.conversation.id = :convId AND m.sender.id != :userId AND m.isRead = false")
    void markAllAsRead(@Param("convId") UUID convId, @Param("userId") UUID userId);

    @Query("SELECT m FROM Message m WHERE m.conversation.id = :convId ORDER BY m.createdAt DESC")
    List<Message> findTopByConversationIdOrderByCreatedAtDesc(
            @Param("convId") UUID convId, Pageable pageable);

    @Query("SELECT m FROM Message m WHERE m.conversation.id = :convId AND m.createdAt < :before ORDER BY m.createdAt DESC")
    List<Message> findByConversationIdAndCreatedAtBeforeOrderByCreatedAtDesc(
            @Param("convId") UUID convId,
            @Param("before") Instant before,
            Pageable pageable);
}
