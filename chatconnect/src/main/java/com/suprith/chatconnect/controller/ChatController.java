package com.suprith.chatconnect.controller;

import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import com.suprith.chatconnect.entity.Message;
import com.suprith.chatconnect.entity.User;
import com.suprith.chatconnect.repository.UserRepository;
import com.suprith.chatconnect.service.BlockService;
import com.suprith.chatconnect.service.MessageService;
import com.suprith.chatconnect.websocket.ChatMessage;

import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
public class ChatController {

    private final SimpMessagingTemplate messagingTemplate;

    private final UserRepository userRepository;

    private final MessageService messageService;

    private final BlockService blockService;

    @MessageMapping("/chat")

    public void send(ChatMessage chat){

        User sender=userRepository.findById(chat.getSenderId())
                .orElseThrow();

        User receiver=userRepository.findById(chat.getReceiverId())
                .orElseThrow();

        // If either side has blocked the other, silently drop the message
        // instead of saving/delivering it - the sender sees it "sent" the
        // same as WhatsApp does, no error, no notification to either side.
        if (blockService.isBlockedEitherWay(sender.getId(), receiver.getId())) {
            return;
        }

        Message message=Message.builder()

                .sender(sender)

                .receiver(receiver)

                .content(chat.getContent())

                .fileUrl(chat.getFileUrl())

                .fileName(chat.getFileName())

                .fileType(chat.getFileType())

                .replyToContent(chat.getReplyToContent())

                .replyToSender(chat.getReplyToSender())

                .snap(chat.isSnap())

                .build();

        Message saved = messageService.save(message);

        chat.setMessageId(saved.getId());

        chat.setType("MESSAGE");

        ChatMessage forReceiver = chat;

        if (chat.isSnap()) {

            // the receiver never gets the image over the open socket message -
            // they have to explicitly open it via POST /api/messages/{id}/view-snap,
            // which is the only place the URL is ever revealed to them
            forReceiver = ChatMessage.builder()
                    .senderId(chat.getSenderId())
                    .receiverId(chat.getReceiverId())
                    .senderName(chat.getSenderName())
                    .receiverName(chat.getReceiverName())
                    .content(chat.getContent())
                    .time(chat.getTime())
                    .type("MESSAGE")
                    .messageId(saved.getId())
                    .snap(true)
                    .snapOpened(false)
                    .build();

        }

        messagingTemplate.convertAndSendToUser(

                receiver.getEmail(),

                "/queue/messages",

                forReceiver

        );

        messagingTemplate.convertAndSendToUser(

                sender.getEmail(),

                "/queue/messages",

                chat

        );

    }

    @MessageMapping("/seen")

    public void seen(ChatMessage chat){

        // chat.senderId = the reader (the person who just opened the chat)
        // chat.receiverId = the other person, whose sent messages should now be marked seen

        User reader = userRepository.findById(chat.getSenderId()).orElseThrow();

        User otherUser = userRepository.findById(chat.getReceiverId()).orElseThrow();

        messageService.markSeen(reader.getId(), otherUser.getId());

        ChatMessage seenEvent = ChatMessage.builder()

                .type("SEEN")

                .senderId(reader.getId())

                .receiverId(otherUser.getId())

                .build();

        messagingTemplate.convertAndSendToUser(

                otherUser.getEmail(),

                "/queue/messages",

                seenEvent

        );

    }

    @MessageMapping("/delete")

    public void delete(ChatMessage chat){

        User requester = userRepository.findById(chat.getSenderId()).orElseThrow();

        User otherUser = userRepository.findById(chat.getReceiverId()).orElseThrow();

        Message deleted = messageService.deleteMessage(chat.getMessageId(), requester.getId());

        ChatMessage deleteEvent = ChatMessage.builder()

                .type("DELETE")

                .messageId(deleted.getId())

                .senderId(requester.getId())

                .receiverId(otherUser.getId())

                .build();

        messagingTemplate.convertAndSendToUser(

                otherUser.getEmail(),

                "/queue/messages",

                deleteEvent

        );

        messagingTemplate.convertAndSendToUser(

                requester.getEmail(),

                "/queue/messages",

                deleteEvent

        );

    }


    @MessageMapping("/edit")

    public void edit(ChatMessage chat){

        User requester = userRepository.findById(chat.getSenderId()).orElseThrow();

        User otherUser = userRepository.findById(chat.getReceiverId()).orElseThrow();

        Message edited = messageService.editMessage(chat.getMessageId(), requester.getId(), chat.getContent());

        ChatMessage editEvent = ChatMessage.builder()

                .type("EDIT")

                .messageId(edited.getId())

                .senderId(requester.getId())

                .receiverId(otherUser.getId())

                .content(edited.getContent())

                .edited(true)

                .build();

        messagingTemplate.convertAndSendToUser(otherUser.getEmail(), "/queue/messages", editEvent);

        messagingTemplate.convertAndSendToUser(requester.getEmail(), "/queue/messages", editEvent);

    }

    @MessageMapping("/reaction")

    public void react(ChatMessage chat){

        User requester = userRepository.findById(chat.getSenderId()).orElseThrow();

        User otherUser = userRepository.findById(chat.getReceiverId()).orElseThrow();

        Message reacted = messageService.toggleReaction(chat.getMessageId(), requester.getId(), chat.getEmoji());

        ChatMessage reactionEvent = ChatMessage.builder()

                .type("REACTION")

                .messageId(reacted.getId())

                .senderId(requester.getId())

                .receiverId(otherUser.getId())

                .reactions(reacted.getReactions())

                .build();

        messagingTemplate.convertAndSendToUser(otherUser.getEmail(), "/queue/messages", reactionEvent);

        messagingTemplate.convertAndSendToUser(requester.getEmail(), "/queue/messages", reactionEvent);

    }

    @MessageMapping("/pin")

    public void pin(ChatMessage chat){

        User requester = userRepository.findById(chat.getSenderId()).orElseThrow();

        User otherUser = userRepository.findById(chat.getReceiverId()).orElseThrow();

        Message pinned = messageService.togglePin(chat.getMessageId(), requester.getId());

        ChatMessage pinEvent = ChatMessage.builder()

                .type(pinned.isPinned() ? "PIN" : "UNPIN")

                .messageId(pinned.getId())

                .senderId(requester.getId())

                .receiverId(otherUser.getId())

                .pinned(pinned.isPinned())

                .build();

        messagingTemplate.convertAndSendToUser(otherUser.getEmail(), "/queue/messages", pinEvent);

        messagingTemplate.convertAndSendToUser(requester.getEmail(), "/queue/messages", pinEvent);

    }

    @MessageMapping("/forward")

    public void forward(ChatMessage chat){

        // senderId = forwarder, receiverId = target conversation partner to forward INTO,
        // messageId = the original message being forwarded

        User forwarder = userRepository.findById(chat.getSenderId()).orElseThrow();

        User targetReceiver = userRepository.findById(chat.getReceiverId()).orElseThrow();

        Message forwarded = messageService.forwardMessage(chat.getMessageId(), forwarder.getId(), targetReceiver.getId());

        ChatMessage forwardEvent = ChatMessage.builder()

                .type("MESSAGE")

                .messageId(forwarded.getId())

                .senderId(forwarder.getId())

                .receiverId(targetReceiver.getId())

                .content(forwarded.getContent())

                .fileUrl(forwarded.getFileUrl())

                .fileName(forwarded.getFileName())

                .fileType(forwarded.getFileType())

                .forwarded(true)

                .time(java.time.format.DateTimeFormatter.ofPattern("hh:mm a").format(java.time.LocalDateTime.now()))

                .build();

        messagingTemplate.convertAndSendToUser(targetReceiver.getEmail(), "/queue/messages", forwardEvent);

        messagingTemplate.convertAndSendToUser(forwarder.getEmail(), "/queue/messages", forwardEvent);

    }

}
