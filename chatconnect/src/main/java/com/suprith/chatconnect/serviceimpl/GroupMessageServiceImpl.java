package com.suprith.chatconnect.serviceimpl;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.stereotype.Service;

import com.suprith.chatconnect.dto.GroupMessageDto;
import com.suprith.chatconnect.entity.ChatGroup;
import com.suprith.chatconnect.entity.GroupMessage;
import com.suprith.chatconnect.entity.User;
import com.suprith.chatconnect.repository.ChatGroupRepository;
import com.suprith.chatconnect.repository.GroupMemberRepository;
import com.suprith.chatconnect.repository.GroupMessageRepository;
import com.suprith.chatconnect.repository.UserRepository;
import com.suprith.chatconnect.service.GroupMessageService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GroupMessageServiceImpl implements GroupMessageService {

    private final GroupMessageRepository repository;

    private final ChatGroupRepository groupRepository;

    private final GroupMemberRepository memberRepository;

    private final UserRepository userRepository;

    @Override
    public GroupMessage send(Long groupId, Long senderId, String content, String fileUrl, String fileName,
                              String fileType, String replyToContent, String replyToSender) {

        requireMember(groupId, senderId);

        ChatGroup group = groupRepository.findById(groupId).orElseThrow();

        User sender = userRepository.findById(senderId).orElseThrow();

        GroupMessage message = GroupMessage.builder()
                .group(group)
                .sender(sender)
                .content(content)
                .fileUrl(fileUrl)
                .fileName(fileName)
                .fileType(fileType)
                .replyToContent(replyToContent)
                .replyToSender(replyToSender)
                .build();

        return repository.save(message);

    }

    @Override
    public List<GroupMessageDto> getConversation(Long groupId, Long viewerId) {

        requireMember(groupId, viewerId);

        return repository.findByGroupId(groupId)
                .stream()
                .filter(m -> !m.getDeletedFor().contains(viewerId))
                .map(this::toDto)
                .toList();

    }

    @Override
    public int markSeen(Long messageId, Long readerId) {

        GroupMessage message = repository.findById(messageId).orElseThrow();

        message.getSeenBy().add(readerId);

        repository.save(message);

        return message.getSeenBy().size();

    }

    @Override
    public GroupMessage deleteMessage(Long messageId, Long requesterId) {

        GroupMessage message = repository.findById(messageId).orElseThrow();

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

        GroupMessage message = repository.findById(messageId).orElseThrow();

        requireMember(message.getGroup().getId(), requesterId);

        message.getDeletedFor().add(requesterId);

        repository.save(message);

    }

    @Override
    public GroupMessage editMessage(Long messageId, Long requesterId, String newContent) {

        GroupMessage message = repository.findById(messageId).orElseThrow();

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
    public GroupMessage toggleReaction(Long messageId, Long userId, String emoji) {

        GroupMessage message = repository.findById(messageId).orElseThrow();

        requireMember(message.getGroup().getId(), userId);

        String existing = message.getReactions().get(userId);

        if (existing != null && existing.equals(emoji)) {
            message.getReactions().remove(userId);
        } else {
            message.getReactions().put(userId, emoji);
        }

        return repository.save(message);

    }

    @Override
    public GroupMessage togglePin(Long messageId, Long requesterId) {

        GroupMessage message = repository.findById(messageId).orElseThrow();

        requireMember(message.getGroup().getId(), requesterId);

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
    public List<GroupMessageDto> searchConversation(Long groupId, Long viewerId, String keyword) {

        requireMember(groupId, viewerId);

        return repository.search(groupId, keyword)
                .stream()
                .filter(m -> !m.getDeletedFor().contains(viewerId))
                .map(this::toDto)
                .toList();

    }

    // ---------------- INTERNAL ----------------

    private void requireMember(Long groupId, Long userId) {

        if (!memberRepository.existsByGroupIdAndUserId(groupId, userId)) {
            throw new RuntimeException("You are not a member of this group.");
        }

    }

    private GroupMessageDto toDto(GroupMessage message) {

        return GroupMessageDto.builder()
                .id(message.getId())
                .groupId(message.getGroup().getId())
                .senderId(message.getSender().getId())
                .senderName(message.getSender().getFirstName())
                .senderImage(message.getSender().getProfileImage())
                .content(message.getContent())
                .fileUrl(message.getFileUrl())
                .fileName(message.getFileName())
                .fileType(message.getFileType())
                .replyToContent(message.getReplyToContent())
                .replyToSender(message.getReplyToSender())
                .deleted(message.isDeleted())
                .edited(message.isEdited())
                .pinned(message.isPinned())
                .reactions(message.getReactions())
                .seenCount(message.getSeenBy().size())
                .sentDate(message.getSentAt().format(DateTimeFormatter.ofPattern("dd MMM yyyy")))
                .sentAt(message.getSentAt().format(DateTimeFormatter.ofPattern("hh:mm a")))
                .build();

    }

}
