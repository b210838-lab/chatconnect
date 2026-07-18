package com.suprith.chatconnect.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.suprith.chatconnect.entity.ChatGroup;

public interface ChatGroupRepository extends JpaRepository<ChatGroup, Long> {

    long countByCreatedAtAfter(LocalDateTime dateTime);

    List<ChatGroup> findAllByOrderByCreatedAtDesc();

    @Modifying
    @Query("UPDATE ChatGroup g SET g.createdBy = null WHERE g.createdBy.id = :userId")
    void clearCreatedBy(@Param("userId") Long userId);

}
