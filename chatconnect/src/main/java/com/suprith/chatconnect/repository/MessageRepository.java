package com.suprith.chatconnect.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.suprith.chatconnect.entity.Message;
import com.suprith.chatconnect.entity.User;

public interface MessageRepository
        extends JpaRepository<Message,Long>{

    @Query("SELECT m FROM Message m " +
            "WHERE (m.sender = :user1 AND m.receiver = :user2) " +
            "OR (m.sender = :user2 AND m.receiver = :user1) " +
            "ORDER BY m.sentAt ASC")
    List<Message> findConversation(
            @Param("user1") User user1,
            @Param("user2") User user2
    );

    @Query("SELECT m FROM Message m " +
            "WHERE m.sender = :sender AND m.receiver = :receiver AND m.seen = false")
    List<Message> findUnseen(
            @Param("sender") User sender,
            @Param("receiver") User receiver
    );

    @Query("SELECT m FROM Message m " +
            "WHERE ((m.sender = :user1 AND m.receiver = :user2) " +
            "OR (m.sender = :user2 AND m.receiver = :user1)) " +
            "AND m.pinned = true " +
            "ORDER BY m.pinnedAt DESC")
    List<Message> findPinned(
            @Param("user1") User user1,
            @Param("user2") User user2
    );

    @Query("SELECT m FROM Message m " +
            "WHERE ((m.sender = :user1 AND m.receiver = :user2) " +
            "OR (m.sender = :user2 AND m.receiver = :user1)) " +
            "AND m.deleted = false " +
            "AND LOWER(m.content) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "ORDER BY m.sentAt ASC")
    List<Message> searchConversation(
            @Param("user1") User user1,
            @Param("user2") User user2,
            @Param("keyword") String keyword
    );

    @Query("SELECT m FROM Message m WHERE :userId MEMBER OF m.starredBy AND m.deleted = false ORDER BY m.sentAt DESC")
    List<Message> findStarredByUser(@Param("userId") Long userId);

    @Query("SELECT m FROM Message m WHERE m.sender.id = :userId OR m.receiver.id = :userId ORDER BY m.sentAt DESC")
    List<Message> findAllForUserOrderBySentAtDesc(@Param("userId") Long userId);

    @Query("SELECT m FROM Message m WHERE m.sender.id = :userId OR m.receiver.id = :userId")
    List<Message> findBySenderIdOrReceiverId(@Param("userId") Long userId);

    long countBySentAtAfter(LocalDateTime dateTime);

    @Query("SELECT m FROM Message m ORDER BY m.sentAt DESC")
    List<Message> findRecent(Pageable pageable);

}