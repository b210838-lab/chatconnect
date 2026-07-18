package com.suprith.chatconnect.service;

import java.util.List;
import java.util.Map;

import com.suprith.chatconnect.dto.MessageDto;
import com.suprith.chatconnect.entity.Message;

public interface MessageService {

    Message save(Message message);

    List<MessageDto> getConversation(Long senderId,
                                     Long receiverId);

    void markSeen(Long readerId, Long otherUserId);

    /** Delete for everyone. Only the original sender may do this. */
    Message deleteMessage(Long messageId, Long requesterId);

    /** Delete for me only — message stays visible for the other participant. */
    void deleteForMe(Long messageId, Long requesterId);

    /** Mark a view-once snap as opened by its recipient; the image is then never shown again. */
    Message markSnapViewed(Long messageId, Long viewerId);

    /** Edit a message's text content. Only the original sender may do this. */
    Message editMessage(Long messageId, Long requesterId, String newContent);

    /** Add/replace/remove (if same emoji sent again) a user's reaction on a message. */
    Message toggleReaction(Long messageId, Long userId, String emoji);

    /** Toggle pin state of a message. */
    Message togglePin(Long messageId, Long requesterId);

    /** Toggle star state of a message for a given user (personal, not global). */
    Message toggleStar(Long messageId, Long userId);

    /** Forward an existing message's content/attachment to another conversation. */
    Message forwardMessage(Long originalMessageId, Long forwarderId, Long targetReceiverId);

    List<MessageDto> searchConversation(Long user1Id, Long user2Id, String keyword);

    List<MessageDto> getPinned(Long user1Id, Long user2Id);

    List<MessageDto> getStarred(Long userId);

    /** Latest message (if any) with each of the user's contacts, keyed by the other party's id. Powers the sidebar preview. */
    Map<Long, MessageDto> getLastMessagePreviews(Long userId);

}
