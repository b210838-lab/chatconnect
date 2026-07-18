package com.suprith.chatconnect.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.suprith.chatconnect.entity.ReportedUser;

public interface ReportedUserRepository extends JpaRepository<ReportedUser, Long> {

    List<ReportedUser> findAllByOrderByCreatedAtDesc();

    void deleteByReporterId(Long reporterId);

    void deleteByReportedId(Long reportedId);

}
