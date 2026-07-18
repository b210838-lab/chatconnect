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
public class GroupMessageDto {

    private Long id;

    private Long groupId;

    private Long senderId;

    private String senderName;

    private String senderImage;

    private String content;

    private String sentAt;

    private String sentDate;

    private String fileUrl;

    private String fileName;

    private String fileType;

    private String replyToContent;

    private String replyToSender;

    private boolean deleted;

    private boolean edited;

    private boolean pinned;

    private Map<Long, String> reactions;

    private int seenCount;

}
