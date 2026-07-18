package com.suprith.chatconnect.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** One shared URL surfaced in the right-panel Links tab. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LinkItemDto {

    private Long messageId;

    private String url;

    private String messageText;

    private String senderName;

    private String sentAt;

}
