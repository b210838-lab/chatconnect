package com.suprith.chatconnect.websocket;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TypingMessage {

    private Long senderId;

    private Long receiverId;

    private String senderName;

    private boolean typing;

}