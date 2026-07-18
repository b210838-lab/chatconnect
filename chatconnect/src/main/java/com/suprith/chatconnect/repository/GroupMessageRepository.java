package com.suprith.chatconnect.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.suprith.chatconnect.entity.GroupMessage;

public interface GroupMessageRepository extends JpaRepository<GroupMessage, Long> {

    @Query("SELECT gm FROM GroupMessage gm WHERE gm.group.id = :groupId ORDER BY gm.sentAt ASC")
    List<GroupMessage> findByGroupId(@Param("groupId") Long groupId);

    Optional<GroupMessage> findFirstByGroupIdOrderBySentAtDesc(Long groupId);

    @Query("SELECT gm FROM GroupMessage gm WHERE gm.group.id = :groupId AND gm.pinned = true ORDER BY gm.pinnedAt DESC")
    List<GroupMessage> findPinned(@Param("groupId") Long groupId);

    @Query("SELECT gm FROM GroupMessage gm WHERE gm.group.id = :groupId AND gm.deleted = false " +
            "AND LOWER(gm.content) LIKE LOWER(CONCAT('%', :keyword, '%')) ORDER BY gm.sentAt ASC")
    List<GroupMessage> search(@Param("groupId") Long groupId, @Param("keyword") String keyword);

    @Query("SELECT COUNT(gm) FROM GroupMessage gm WHERE gm.group.id = :groupId AND gm.sender.id <> :userId " +
            "AND :userId NOT MEMBER OF gm.seenBy AND gm.deleted = false")
    long countUnseen(@Param("groupId") Long groupId, @Param("userId") Long userId);

    void deleteByGroupId(Long groupId);

    List<GroupMessage> findBySenderId(Long senderId);

    long countBySentAtAfter(LocalDateTime dateTime);

}
