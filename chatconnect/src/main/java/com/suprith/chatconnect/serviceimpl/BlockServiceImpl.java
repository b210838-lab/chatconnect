package com.suprith.chatconnect.serviceimpl;

import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.stereotype.Service;

import com.suprith.chatconnect.dto.BlockedUserDto;
import com.suprith.chatconnect.entity.BlockedUser;
import com.suprith.chatconnect.entity.User;
import com.suprith.chatconnect.repository.BlockedUserRepository;
import com.suprith.chatconnect.repository.UserRepository;
import com.suprith.chatconnect.service.BlockService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class BlockServiceImpl implements BlockService {

    private final BlockedUserRepository repository;

    private final UserRepository userRepository;

    @Override
    public void block(Long blockerId, Long targetId) {

        if (blockerId.equals(targetId)) {
            throw new RuntimeException("You cannot block yourself.");
        }

        if (repository.existsByBlockerIdAndBlockedId(blockerId, targetId)) {
            return; // already blocked, nothing to do
        }

        User blocker = userRepository.findById(blockerId).orElseThrow();

        User target = userRepository.findById(targetId).orElseThrow();

        repository.save(BlockedUser.builder().blocker(blocker).blocked(target).build());

    }

    @Override
    public void unblock(Long blockerId, Long targetId) {

        repository.deleteByBlockerIdAndBlockedId(blockerId, targetId);

    }

    @Override
    public boolean isBlocked(Long blockerId, Long targetId) {

        return repository.existsByBlockerIdAndBlockedId(blockerId, targetId);

    }

    @Override
    public boolean isBlockedEitherWay(Long userAId, Long userBId) {

        return repository.existsByBlockerIdAndBlockedId(userAId, userBId)
                || repository.existsByBlockerIdAndBlockedId(userBId, userAId);

    }

    @Override
    public List<BlockedUserDto> getBlockedUsers(Long blockerId) {

        return repository.findByBlockerId(blockerId).stream()
                .map(bu -> BlockedUserDto.builder()
                        .userId(bu.getBlocked().getId())
                        .firstName(bu.getBlocked().getFirstName())
                        .lastName(bu.getBlocked().getLastName())
                        .profileImage(bu.getBlocked().getProfileImage())
                        .blockedAt(bu.getBlockedAt().format(DateTimeFormatter.ofPattern("dd MMM yyyy")))
                        .build())
                .toList();

    }

}
