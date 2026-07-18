package com.suprith.chatconnect.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.suprith.chatconnect.entity.User;

public interface UserRepository extends JpaRepository<User, Long> {

    @Query("SELECT u FROM User u JOIN FETCH u.role WHERE u.email = :email")
    Optional<User> findByEmail(@Param("email") String email);

    boolean existsByEmail(String email);

    @Query("SELECT u FROM User u JOIN FETCH u.role WHERE u.phone = :phone")
    Optional<User> findByPhone(@Param("phone") String phone);

    boolean existsByPhone(String phone);

    List<User> findByEmailNot(String email);

    @Query("SELECT u FROM User u JOIN FETCH u.role WHERE u.email <> :email AND u.role.name <> 'ADMIN'")
    List<User> findChatContactsFor(@Param("email") String email);

    long countByOnlineTrue();

    long countByEnabledFalse();

    long countByCreatedAtAfter(LocalDateTime dateTime);

    long countByRoleName(String roleName);

    @Query("SELECT u FROM User u LEFT JOIN FETCH u.role ORDER BY u.createdAt DESC")
    List<User> findAllWithRoleOrderByCreatedAtDesc();

}