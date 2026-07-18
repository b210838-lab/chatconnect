package com.suprith.chatconnect.websocket;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Membership / metadata change event for a group (rename, add/remove member,
 * promote/demote, delete). Sent to each affected member's personal queue so
 * their sidebar and member list stay in sync in real time.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GroupEvent {

    private String type; // CREATED | RENAMED | DESCRIPTION_UPDATED | IMAGE_UPDATED | MEMBER_ADDED | MEMBER_REMOVED | PROMOTED | DEMOTED | LEFT | DELETED

    private Long groupId;

    private String groupName;

    private Long actorId;

    private String actorName;

    private Long targetUserId;

    private String targetUserName;

}
