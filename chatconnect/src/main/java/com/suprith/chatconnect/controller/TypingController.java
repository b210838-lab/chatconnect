package com.suprith.chatconnect.controller;

import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import com.suprith.chatconnect.websocket.TypingMessage;

import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
public class TypingController {

    private final SimpMessagingTemplate messagingTemplate;

    @MessageMapping("/typing")
    public void typing(

            @Payload TypingMessage typingMessage

    ){

        messagingTemplate.convertAndSend(

                "/topic/typing",

                typingMessage

        );

    }

}