package com.suprith.chatconnect.service;

import java.util.List;

import com.suprith.chatconnect.dto.GroupDetailDto;
import com.suprith.chatconnect.dto.GroupSummaryDto;

public interface GroupService {

    GroupDetailDto createGroup(Long creatorId, String name, String description, List<Long> memberIds);

    List<GroupSummaryDto> getMyGroups(Long userId);

    GroupDetailDto getGroupDetail(Long groupId, Long viewerId);

    GroupDetailDto renameGroup(Long groupId, Long requesterId, String newName);

    GroupDetailDto updateDescription(Long groupId, Long requesterId, String description);

    GroupDetailDto updateGroupImage(Long groupId, Long requesterId, String imageUrl);

    GroupDetailDto addMembers(Long groupId, Long requesterId, List<Long> memberIds);

    GroupDetailDto removeMember(Long groupId, Long requesterId, Long memberId);

    GroupDetailDto promoteToAdmin(Long groupId, Long requesterId, Long memberId);

    GroupDetailDto demoteAdmin(Long groupId, Long requesterId, Long memberId);

    void leaveGroup(Long groupId, Long userId);

    void deleteGroup(Long groupId, Long requesterId);

    boolean isMember(Long groupId, Long userId);

    /** All current member user ids of a group — used by the websocket layer to fan out events. */
    List<Long> getMemberIds(Long groupId);

}
