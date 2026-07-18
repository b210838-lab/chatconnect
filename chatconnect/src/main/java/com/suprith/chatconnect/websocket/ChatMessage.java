package com.suprith.chatconnect.websocket;

import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatMessage {

    private Long senderId;

    private Long receiverId;

    private String senderName;

    private String receiverName;

    private String content;

    private String time;

    private String fileUrl;

    private String fileName;

    private String fileType;

    private String replyToContent;

    private String replyToSender;

    @Builder.Default
    private String type = "MESSAGE"; // MESSAGE | SEEN | DELETE | DELETE_FOR_ME | EDIT | REACTION | PIN | UNPIN | FORWARD | SNAP_VIEWED

    private Long messageId;

    /** marks an outgoing photo message as a Snapchat-style view-once snap */
    private boolean snap;

    private boolean snapOpened;

    // ---- Phase 2 additions ----

    /** emoji used for a REACTION event */
    private String emoji;

    /** full userId -> emoji map on the message, sent with REACTION events */
    private Map<Long, String> reactions;

    private boolean edited;

    private boolean pinned;

    private boolean forwarded;

    /** id of the target receiver's conversation this was forwarded into (FORWARD events) */
    private Long forwardTargetId;

}