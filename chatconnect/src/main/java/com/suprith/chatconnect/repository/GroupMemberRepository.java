package com.suprith.chatconnect.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.suprith.chatconnect.entity.GroupMember;

public interface GroupMemberRepository extends JpaRepository<GroupMember, Long> {

    List<GroupMember> findByGroupIdOrderByJoinedAtAsc(Long groupId);

    Optional<GroupMember> findByGroupIdAndUserId(Long groupId, Long userId);

    boolean existsByGroupIdAndUserId(Long groupId, Long userId);

    void deleteByGroupIdAndUserId(Long groupId, Long userId);

    void deleteByGroupId(Long groupId);

    void deleteByUserId(Long userId);

    long countByGroupIdAndAdminTrue(Long groupId);

    long countByGroupId(Long groupId);

    @Query("SELECT gm FROM GroupMember gm WHERE gm.user.id = :userId ORDER BY gm.joinedAt ASC")
    List<GroupMember> findByUserId(@Param("userId") Long userId);

}
