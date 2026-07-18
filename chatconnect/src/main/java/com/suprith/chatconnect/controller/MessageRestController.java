package com.suprith.chatconnect.controller;

import java.util.List;
import java.util.Map;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.suprith.chatconnect.dto.MessageDto;
import com.suprith.chatconnect.entity.Message;
import com.suprith.chatconnect.repository.UserRepository;
import com.suprith.chatconnect.service.MessageService;
import com.suprith.chatconnect.websocket.ChatMessage;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/messages")
@RequiredArgsConstructor
public class MessageRestController {

    private final MessageService messageService;

    private final UserRepository userRepository;

    private final SimpMessagingTemplate messagingTemplate;

    @GetMapping("/{senderId}/{receiverId}")

    public List<MessageDto> getConversation(

            @PathVariable Long senderId,

            @PathVariable Long receiverId

    ) {

        return messageService.getConversation(

                senderId,

                receiverId

        );

    }

    // ---------------- SEARCH ----------------

    @GetMapping("/{senderId}/{receiverId}/search")

    public List<MessageDto> search(

            @PathVariable Long senderId,

            @PathVariable Long receiverId,

            @RequestParam("q") String keyword

    ) {

        return messageService.searchConversation(senderId, receiverId, keyword);

    }

    // ---------------- PINNED ----------------

    @GetMapping("/{senderId}/{receiverId}/pinned")

    public List<MessageDto> pinned(

            @PathVariable Long senderId,

            @PathVariable Long receiverId

    ) {

        return messageService.getPinned(senderId, receiverId);

    }

    // ---------------- STARRED (across all conversations, personal) ----------------

    @GetMapping("/starred/{userId}")

    public List<MessageDto> starred(@PathVariable Long userId) {

        return messageService.getStarred(userId);

    }

    // ---------------- SIDEBAR PREVIEWS ----------------

    @GetMapping("/previews/{userId}")

    public Map<Long, MessageDto> previews(@PathVariable Long userId) {

        return messageService.getLastMessagePreviews(userId);

    }

    @PostMapping("/{messageId}/star")

    public Map<String, Object> star(

            @PathVariable Long messageId,

            @RequestParam Long userId

    ) {

        var message = messageService.toggleStar(messageId, userId);

        return Map.of("messageId", messageId, "starred", message.getStarredBy().contains(userId));

    }

    // ---------------- DELETE FOR ME ----------------

    @DeleteMapping("/{messageId}/for-me")

    public Map<String, Object> deleteForMe(

            @PathVariable Long messageId,

            @RequestParam Long userId

    ) {

        messageService.deleteForMe(messageId, userId);

        return Map.of("messageId", messageId, "deletedForMe", true);

    }

    // ---------------- OPEN A SNAP (view-once) ----------------

    @PostMapping("/{messageId}/view-snap")

    public Map<String, Object> viewSnap(

            @PathVariable Long messageId,

            @RequestParam Long userId

    ) {

        Message opened = messageService.markSnapViewed(messageId, userId);

        userRepository.findById(opened.getSender().getId()).ifPresent(originalSender -> {

            ChatMessage viewedEvent = ChatMessage.builder()
                    .type("SNAP_VIEWED")
                    .messageId(opened.getId())
                    .senderId(userId)
                    .receiverId(originalSender.getId())
                    .build();

            messagingTemplate.convertAndSendToUser(originalSender.getEmail(), "/queue/messages", viewedEvent);

        });

        return Map.of(
                "messageId", opened.getId(),
                "fileUrl", opened.getFileUrl(),
                "fileName", opened.getFileName() == null ? "" : opened.getFileName(),
                "fileType", opened.getFileType() == null ? "" : opened.getFileType()
        );

    }

}
