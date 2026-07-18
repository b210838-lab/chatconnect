package com.suprith.chatconnect.dto.admin;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One entry in the admin dashboard's "recent activity" feed. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminActivityDto {

    /** e.g. USER_JOINED, GROUP_CREATED, MESSAGE_SENT, USER_REPORTED */
    private String type;

    private String icon;

    private String description;

    private LocalDateTime timestamp;

    private String timeAgo;

}
