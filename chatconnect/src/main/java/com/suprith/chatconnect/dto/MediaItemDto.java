package com.suprith.chatconnect.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** One shared photo/video/audio/document surfaced in the right-panel Media/Files tabs. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MediaItemDto {

    private Long messageId;

    private String url;

    private String fileName;

    private String fileType;

    private String senderName;

    private String sentAt;

}
