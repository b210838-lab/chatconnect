package com.suprith.chatconnect.controller;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import com.suprith.chatconnect.entity.GroupMessage;
import com.suprith.chatconnect.entity.User;
import com.suprith.chatconnect.repository.UserRepository;
import com.suprith.chatconnect.service.GroupMessageService;
import com.suprith.chatconnect.websocket.GroupChatMessage;

import lombok.RequiredArgsConstructor;

/**
 * Real-time transport for group conversations. Kept separate from {@link ChatController}
 * (the existing 1-to-1 chat controller) so nothing about the working 1-to-1 flow is touched.
 * All events fan out on "/topic/group.{groupId}", which every member's client subscribes to
 * while that group is open; {@code GroupSubscriptionInterceptor} enforces that only actual
 * members may subscribe to a given group's topic.
 */
@Controller
@RequiredArgsConstructor
public class GroupChatController {

    private final SimpMessagingTemplate messagingTemplate;

    private final UserRepository userRepository;

    private final GroupMessageService groupMessageService;

    private void broadcast(GroupChatMessage chat) {

        messagingTemplate.convertAndSend("/topic/group." + chat.getGroupId(), chat);

    }

    @MessageMapping("/group.send")
    public void send(GroupChatMessage chat) {

        GroupMessage saved = groupMessageService.send(
                chat.getGroupId(),
                chat.getSenderId(),
                chat.getContent(),
                chat.getFileUrl(),
                chat.getFileName(),
                chat.getFileType(),
                chat.getReplyToContent(),
                chat.getReplyToSender()
        );

        User sender = userRepository.findById(chat.getSenderId()).orElseThrow();

        chat.setMessageId(saved.getId());
        chat.setType("MESSAGE");
        chat.setSenderName(sender.getFirstName());
        chat.setSenderImage(sender.getProfileImage());
        chat.setTime(DateTimeFormatter.ofPattern("hh:mm a").format(LocalDateTime.now()));

        broadcast(chat);

    }

    @MessageMapping("/group.seen")
    public void seen(GroupChatMessage chat) {

        int seenCount = groupMessageService.markSeen(chat.getMessageId(), chat.getSenderId());

        chat.setType("SEEN");
        chat.setSeenCount(seenCount);

        broadcast(chat);

    }

    @MessageMapping("/group.delete")
    public void delete(GroupChatMessage chat) {

        GroupMessage deleted = groupMessageService.deleteMessage(chat.getMessageId(), chat.getSenderId());

        chat.setMessageId(deleted.getId());
        chat.setType("DELETE");

        broadcast(chat);

    }

    @MessageMapping("/group.edit")
    public void edit(GroupChatMessage chat) {

        GroupMessage edited = groupMessageService.editMessage(chat.getMessageId(), chat.getSenderId(), chat.getContent());

        chat.setType("EDIT");
        chat.setContent(edited.getContent());
        chat.setEdited(true);

        broadcast(chat);

    }

    @MessageMapping("/group.reaction")
    public void react(GroupChatMessage chat) {

        GroupMessage reacted = groupMessageService.toggleReaction(chat.getMessageId(), chat.getSenderId(), chat.getEmoji());

        chat.setType("REACTION");
        chat.setReactions(reacted.getReactions());

        broadcast(chat);

    }

    @MessageMapping("/group.pin")
    public void pin(GroupChatMessage chat) {

        GroupMessage pinned = groupMessageService.togglePin(chat.getMessageId(), chat.getSenderId());

        chat.setType(pinned.isPinned() ? "PIN" : "UNPIN");
        chat.setPinned(pinned.isPinned());

        broadcast(chat);

    }

    @MessageMapping("/group.typing")
    public void typing(GroupChatMessage chat) {

        chat.setType("TYPING");

        broadcast(chat);

    }

}
