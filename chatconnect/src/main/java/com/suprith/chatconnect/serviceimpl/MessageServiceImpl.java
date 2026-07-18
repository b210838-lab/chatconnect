package com.suprith.chatconnect.serviceimpl;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.suprith.chatconnect.dto.MessageDto;
import com.suprith.chatconnect.entity.Message;
import com.suprith.chatconnect.entity.User;
import com.suprith.chatconnect.repository.MessageRepository;
import com.suprith.chatconnect.repository.UserRepository;
import com.suprith.chatconnect.service.MessageService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MessageServiceImpl implements MessageService {

    private final MessageRepository repository;

    private final UserRepository userRepository;

    @Override
    public Message save(Message message) {

        return repository.save(message);

    }

    /**
     * Maps a Message to a MessageDto from the perspective of {@code viewerId} —
     * i.e. the "starred" flag reflects whether that specific user starred it.
     */
    private MessageDto toDto(Message message, Long viewerId) {

        // A snap's actual image is only ever revealed to the receiving viewer
        // through the dedicated "open snap" endpoint - never through the normal
        // conversation feed - and never again once they've opened it. The
        // sender can always see their own snap.
        boolean isSnap = message.isSnap();
        boolean viewerIsReceiver = viewerId != null && message.getReceiver() != null
                && message.getReceiver().getId().equals(viewerId);
        boolean hideFile = isSnap && viewerIsReceiver;

        return MessageDto.builder()

                .id(message.getId())

                .senderId(message.getSender().getId())

                .receiverId(message.getReceiver().getId())

                .senderName(message.getSender().getFirstName())

                .receiverName(message.getReceiver().getFirstName())

                .content(message.getContent())

                .fileUrl(hideFile ? null : message.getFileUrl())

                .fileName(hideFile ? null : message.getFileName())

                .fileType(hideFile ? null : message.getFileType())

                .replyToContent(message.getReplyToContent())

                .replyToSender(message.getReplyToSender())

                .deleted(message.isDeleted())

                .edited(message.isEdited())

                .pinned(message.isPinned())

                .forwarded(message.isForwarded())

                .snap(message.isSnap())

                .snapOpened(message.isSnapOpened())

                .reactions(message.getReactions())

                .starred(viewerId != null && message.getStarredBy().contains(viewerId))

                .sentDate(

                        message.getSentAt()

                                .format(DateTimeFormatter.ofPattern("dd MMM yyyy"))

                )

                .sentAt(

                        message.getSentAt()

                                .format(DateTimeFormatter.ofPattern("hh:mm a"))

                )

                .seen(message.isSeen())

                .build();

    }

    @Override
    public List<MessageDto> getConversation(Long senderId,
                                            Long receiverId) {

        User sender = userRepository.findById(senderId).orElseThrow();

        User receiver = userRepository.findById(receiverId).orElseThrow();

        return repository

                .findConversation(sender, receiver)

                .stream()

                // hide messages this viewer deleted "for me"
                .filter(m -> !m.getDeletedFor().contains(senderId))

                .map(m -> toDto(m, senderId))

                .toList();

    }

    @Override
    public void markSeen(Long readerId, Long otherUserId) {

        User reader = userRepository.findById(readerId).orElseThrow();

        User otherUser = userRepository.findById(otherUserId).orElseThrow();

        List<Message> unseen = repository.findUnseen(otherUser, reader);

        unseen.forEach(m -> m.setSeen(true));

        repository.saveAll(unseen);

    }

    @Override
    public Message deleteMessage(Long messageId, Long requesterId) {

        Message message = repository.findById(messageId).orElseThrow();

        if (!message.getSender().getId().equals(requesterId)) {

            throw new RuntimeException("You can only delete your own messages for everyone.");

        }

        message.setDeleted(true);

        message.setContent(null);

        message.setFileUrl(null);

        message.setFileName(null);

        message.setFileType(null);

        return repository.save(message);

    }

    @Override
    public void deleteForMe(Long messageId, Long requesterId) {

        Message message = repository.findById(messageId).orElseThrow();

        boolean isParticipant = message.getSender().getId().equals(requesterId)
                || message.getReceiver().getId().equals(requesterId);

        if (!isParticipant) {

            throw new RuntimeException("You can only delete messages from your own conversations.");

        }

        message.getDeletedFor().add(requesterId);

        repository.save(message);

    }

    @Override
    public Message markSnapViewed(Long messageId, Long viewerId) {

        Message message = repository.findById(messageId).orElseThrow();

        if (!message.isSnap()) {
            throw new RuntimeException("Not a snap.");
        }

        if (!message.getReceiver().getId().equals(viewerId)) {
            throw new RuntimeException("Only the recipient can open this snap.");
        }

        message.setSnapOpened(true);

        return repository.save(message);

    }

    @Override
    public Message editMessage(Long messageId, Long requesterId, String newContent) {

        Message message = repository.findById(messageId).orElseThrow();

        if (!message.getSender().getId().equals(requesterId)) {

            throw new RuntimeException("You can only edit your own messages.");

        }

        if (message.isDeleted()) {

            throw new RuntimeException("Cannot edit a deleted message.");

        }

        message.setContent(newContent);

        message.setEdited(true);

        message.setEditedAt(LocalDateTime.now());

        return repository.save(message);

    }

    @Override
    public Message toggleReaction(Long messageId, Long userId, String emoji) {

        Message message = repository.findById(messageId).orElseThrow();

        String existing = message.getReactions().get(userId);

        if (existing != null && existing.equals(emoji)) {

            // same emoji tapped again -> remove reaction
            message.getReactions().remove(userId);

        } else {

            // new reaction, or switching emoji
            message.getReactions().put(userId, emoji);

        }

        return repository.save(message);

    }

    @Override
    public Message togglePin(Long messageId, Long requesterId) {

        Message message = repository.findById(messageId).orElseThrow();

        boolean isParticipant = message.getSender().getId().equals(requesterId)
                || message.getReceiver().getId().equals(requesterId);

        if (!isParticipant) {

            throw new RuntimeException("You can only pin messages from your own conversations.");

        }

        if (message.isPinned()) {

            message.setPinned(false);

            message.setPinnedAt(null);

        } else {

            message.setPinned(true);

            message.setPinnedAt(LocalDateTime.now());

        }

        return repository.save(message);

    }

    @Override
    public Message toggleStar(Long messageId, Long userId) {

        Message message = repository.findById(messageId).orElseThrow();

        if (message.getStarredBy().contains(userId)) {

            message.getStarredBy().remove(userId);

        } else {

            message.getStarredBy().add(userId);

        }

        return repository.save(message);

    }

    @Override
    public Message forwardMessage(Long originalMessageId, Long forwarderId, Long targetReceiverId) {

        Message original = repository.findById(originalMessageId).orElseThrow();

        User forwarder = userRepository.findById(forwarderId).orElseThrow();

        User targetReceiver = userRepository.findById(targetReceiverId).orElseThrow();

        Message forwarded = Message.builder()

                .sender(forwarder)

                .receiver(targetReceiver)

                .content(original.getContent())

                .fileUrl(original.getFileUrl())

                .fileName(original.getFileName())

                .fileType(original.getFileType())

                .forwarded(true)

                .forwardedFromId(original.getId())

                .build();

        return repository.save(forwarded);

    }

    @Override
    public List<MessageDto> searchConversation(Long user1Id, Long user2Id, String keyword) {

        User user1 = userRepository.findById(user1Id).orElseThrow();

        User user2 = userRepository.findById(user2Id).orElseThrow();

        return repository.searchConversation(user1, user2, keyword)

                .stream()

                .filter(m -> !m.getDeletedFor().contains(user1Id))

                .map(m -> toDto(m, user1Id))

                .toList();

    }

    @Override
    public List<MessageDto> getPinned(Long user1Id, Long user2Id) {

        User user1 = userRepository.findById(user1Id).orElseThrow();

        User user2 = userRepository.findById(user2Id).orElseThrow();

        return repository.findPinned(user1, user2)

                .stream()

                .filter(m -> !m.getDeletedFor().contains(user1Id))

                .map(m -> toDto(m, user1Id))

                .toList();

    }

    @Override
    public List<MessageDto> getStarred(Long userId) {

        return repository.findStarredByUser(userId)

                .stream()

                .filter(m -> !m.getDeletedFor().contains(userId))

                .map(m -> toDto(m, userId))

                .toList();

    }

    @Override
    public Map<Long, MessageDto> getLastMessagePreviews(Long userId) {

        Map<Long, MessageDto> previews = new LinkedHashMap<>();

        for (Message m : repository.findAllForUserOrderBySentAtDesc(userId)) {

            if (m.getDeletedFor().contains(userId)) {
                continue;
            }

            Long otherPartyId = m.getSender().getId().equals(userId)
                    ? m.getReceiver().getId()
                    : m.getSender().getId();

            previews.putIfAbsent(otherPartyId, toDto(m, userId));

        }

        return previews;

    }

}
