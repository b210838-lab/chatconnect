package com.suprith.chatconnect.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GroupSummaryDto {

    private Long id;

    private String name;

    private String groupImage;

    private int memberCount;

    private boolean admin;

    private String lastMessagePreview;

    private String lastMessageTime;

    private long unreadCount;

}
