package com.suprith.chatconnect.dto;

import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MessageDto {

    private Long id;

    private Long senderId;

    private Long receiverId;

    private String senderName;

    private String receiverName;

    private String content;

    private String sentAt;

    private boolean seen;

    private String fileUrl;

    private String fileName;

    private String fileType;

    private String replyToContent;

    private String replyToSender;

    private boolean deleted;

    private String sentDate;

    private boolean edited;

    private boolean pinned;

    private boolean forwarded;

    private boolean snap;

    private boolean snapOpened;

    /** userId -> emoji */
    private Map<Long, String> reactions;

    /** whether the *requesting/viewing* user has starred this message */
    private boolean starred;

}