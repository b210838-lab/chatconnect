package com.suprith.chatconnect.dto.admin;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Aggregate numbers shown as summary cards on the admin dashboard. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminStatsDto {

    private long totalUsers;

    private long onlineUsers;

    private long disabledUsers;

    private long newUsersToday;

    private long totalGroups;

    private long newGroupsToday;

    private long totalDirectMessages;

    private long totalGroupMessages;

    private long messagesToday;

    private long blockedRelationships;

    private long openReports;

    private long adminCount;

}
