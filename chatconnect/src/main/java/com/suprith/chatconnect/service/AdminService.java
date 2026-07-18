package com.suprith.chatconnect.service;

import java.util.List;

import com.suprith.chatconnect.dto.admin.AdminActivityDto;
import com.suprith.chatconnect.dto.admin.AdminGroupRowDto;
import com.suprith.chatconnect.dto.admin.AdminReportRowDto;
import com.suprith.chatconnect.dto.admin.AdminStatsDto;
import com.suprith.chatconnect.dto.admin.AdminUserRowDto;

public interface AdminService {

    AdminStatsDto getStats();

    List<AdminUserRowDto> listUsers(String search);

    List<AdminGroupRowDto> listGroups();

    List<AdminReportRowDto> listReports();

    List<AdminActivityDto> recentActivity(int limit);

    /**
     * Applies an admin action ("ENABLE", "DISABLE", "PROMOTE", "DEMOTE") to a target user
     * on behalf of the acting admin. Guards against an admin disabling/demoting themselves
     * and against removing the last remaining admin.
     */
    void performUserAction(Long actingAdminId, Long targetUserId, String action);

    /**
     * Permanently deletes a user account and everything tied to it (direct messages,
     * group messages they sent, group memberships, blocks, reports, settings). Groups
     * they created are kept but detached from them. Guards against an admin deleting
     * their own account or removing the last remaining admin.
     */
    void deleteUser(Long actingAdminId, Long targetUserId);

    /** System-admin override delete: removes the group, its messages, and its memberships. */
    void deleteGroup(Long groupId);

    /** Dismiss (clear) a user report without taking further action. */
    void dismissReport(Long reportId);

}
