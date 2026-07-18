package com.suprith.chatconnect.service;

import java.util.List;

import com.suprith.chatconnect.dto.BlockedUserDto;

public interface BlockService {

    void block(Long blockerId, Long targetId);

    void unblock(Long blockerId, Long targetId);

    boolean isBlocked(Long blockerId, Long targetId);

    /** True if either user has blocked the other - used to silently stop delivery either direction. */
    boolean isBlockedEitherWay(Long userAId, Long userBId);

    List<BlockedUserDto> getBlockedUsers(Long blockerId);

}
