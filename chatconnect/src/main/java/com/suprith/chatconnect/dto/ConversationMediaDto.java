package com.suprith.chatconnect.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Everything the right panel needs for the Media / Files / Links tabs, in one response. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConversationMediaDto {

    private List<MediaItemDto> media; // images + videos

    private List<MediaItemDto> files; // everything else with a fileUrl (docs, audio, etc.)

    private List<LinkItemDto> links;  // plain-text messages containing a URL

}
