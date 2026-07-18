package com.suprith.chatconnect.websocket;

import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** STOMP payload for real-time events inside a group conversation. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GroupChatMessage {

    private Long groupId;

    private Long senderId;

    private String senderName;

    private String senderImage;

    private String content;

    private String time;

    private String fileUrl;

    private String fileName;

    private String fileType;

    private String replyToContent;

    private String replyToSender;

    @Builder.Default
    private String type = "MESSAGE"; // MESSAGE | SEEN | DELETE | EDIT | REACTION | PIN | UNPIN | TYPING

    private Long messageId;

    private String emoji;

    private Map<Long, String> reactions;

    private boolean edited;

    private boolean pinned;

    private int seenCount;

    private boolean typing;

}
