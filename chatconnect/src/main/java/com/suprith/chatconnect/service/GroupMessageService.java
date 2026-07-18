package com.suprith.chatconnect.service;

import java.util.List;

import com.suprith.chatconnect.dto.GroupMessageDto;
import com.suprith.chatconnect.entity.GroupMessage;

public interface GroupMessageService {

    GroupMessage send(Long groupId, Long senderId, String content, String fileUrl, String fileName,
                       String fileType, String replyToContent, String replyToSender);

    List<GroupMessageDto> getConversation(Long groupId, Long viewerId);

    /** Marks a message as read by {@code readerId}; returns the updated seen count. */
    int markSeen(Long messageId, Long readerId);

    GroupMessage deleteMessage(Long messageId, Long requesterId);

    void deleteForMe(Long messageId, Long requesterId);

    GroupMessage editMessage(Long messageId, Long requesterId, String newContent);

    GroupMessage toggleReaction(Long messageId, Long userId, String emoji);

    GroupMessage togglePin(Long messageId, Long requesterId);

    List<GroupMessageDto> searchConversation(Long groupId, Long viewerId, String keyword);

}
