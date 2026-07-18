package com.suprith.chatconnect.serviceimpl;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.suprith.chatconnect.dto.GroupDetailDto;
import com.suprith.chatconnect.dto.GroupMemberDto;
import com.suprith.chatconnect.dto.GroupSummaryDto;
import com.suprith.chatconnect.entity.ChatGroup;
import com.suprith.chatconnect.entity.GroupMember;
import com.suprith.chatconnect.entity.GroupMessage;
import com.suprith.chatconnect.entity.User;
import com.suprith.chatconnect.repository.ChatGroupRepository;
import com.suprith.chatconnect.repository.GroupMemberRepository;
import com.suprith.chatconnect.repository.GroupMessageRepository;
import com.suprith.chatconnect.repository.UserRepository;
import com.suprith.chatconnect.service.GroupService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GroupServiceImpl implements GroupService {

    private final ChatGroupRepository groupRepository;

    private final GroupMemberRepository memberRepository;

    private final GroupMessageRepository groupMessageRepository;

    private final UserRepository userRepository;

    // ---------------- CREATE ----------------

    @Override
    public GroupDetailDto createGroup(Long creatorId, String name, String description, List<Long> memberIds) {

        User creator = userRepository.findById(creatorId).orElseThrow();

        ChatGroup group = ChatGroup.builder()
                .name(name)
                .description(description)
                .createdBy(creator)
                .build();

        group = groupRepository.save(group);

        // creator always joins as admin
        memberRepository.save(GroupMember.builder().group(group).user(creator).admin(true).build());

        Set<Long> uniqueMemberIds = new LinkedHashSet<>(memberIds);
        uniqueMemberIds.remove(creatorId);

        for (Long memberId : uniqueMemberIds) {

            User member = userRepository.findById(memberId).orElseThrow();

            memberRepository.save(GroupMember.builder().group(group).user(member).admin(false).build());

        }

        return toDetailDto(group, creatorId);

    }

    // ---------------- READ ----------------

    @Override
    public List<GroupSummaryDto> getMyGroups(Long userId) {

        List<GroupMember> myMemberships = memberRepository.findByUserId(userId);

        return myMemberships.stream()
                .map(membership -> toSummaryDto(membership, userId))
                .sorted((a, b) -> {
                    // groups with the most recent message activity float to the top
                    String at = a.getLastMessageTime() == null ? "" : a.getLastMessageTime();
                    String bt = b.getLastMessageTime() == null ? "" : b.getLastMessageTime();
                    return bt.compareTo(at);
                })
                .collect(Collectors.toList());

    }

    @Override
    public GroupDetailDto getGroupDetail(Long groupId, Long viewerId) {

        requireMember(groupId, viewerId);

        ChatGroup group = groupRepository.findById(groupId).orElseThrow();

        return toDetailDto(group, viewerId);

    }

    // ---------------- ADMIN ACTIONS ----------------

    @Override
    public GroupDetailDto renameGroup(Long groupId, Long requesterId, String newName) {

        requireAdmin(groupId, requesterId);

        ChatGroup group = groupRepository.findById(groupId).orElseThrow();

        group.setName(newName);

        groupRepository.save(group);

        return toDetailDto(group, requesterId);

    }

    @Override
    public GroupDetailDto updateDescription(Long groupId, Long requesterId, String description) {

        requireAdmin(groupId, requesterId);

        ChatGroup group = groupRepository.findById(groupId).orElseThrow();

        group.setDescription(description);

        groupRepository.save(group);

        return toDetailDto(group, requesterId);

    }

    @Override
    public GroupDetailDto updateGroupImage(Long groupId, Long requesterId, String imageUrl) {

        requireAdmin(groupId, requesterId);

        ChatGroup group = groupRepository.findById(groupId).orElseThrow();

        group.setGroupImage(imageUrl);

        groupRepository.save(group);

        return toDetailDto(group, requesterId);

    }

    @Override
    public GroupDetailDto addMembers(Long groupId, Long requesterId, List<Long> memberIds) {

        requireAdmin(groupId, requesterId);

        ChatGroup group = groupRepository.findById(groupId).orElseThrow();

        for (Long memberId : memberIds) {

            if (memberRepository.existsByGroupIdAndUserId(groupId, memberId)) {
                continue; // already a member, skip silently
            }

            User member = userRepository.findById(memberId).orElseThrow();

            memberRepository.save(GroupMember.builder().group(group).user(member).admin(false).build());

        }

        return toDetailDto(group, requesterId);

    }

    @Override
    public GroupDetailDto removeMember(Long groupId, Long requesterId, Long memberId) {

        requireAdmin(groupId, requesterId);

        if (memberId.equals(requesterId)) {
            throw new RuntimeException("Use leave group instead of removing yourself.");
        }

        GroupMember target = memberRepository.findByGroupIdAndUserId(groupId, memberId)
                .orElseThrow(() -> new RuntimeException("That user is not a member of this group."));

        ensureAdminRemainsAfterRemoving(groupId, target);

        memberRepository.delete(target);

        ChatGroup group = groupRepository.findById(groupId).orElseThrow();

        return toDetailDto(group, requesterId);

    }

    @Override
    public GroupDetailDto promoteToAdmin(Long groupId, Long requesterId, Long memberId) {

        requireAdmin(groupId, requesterId);

        GroupMember target = memberRepository.findByGroupIdAndUserId(groupId, memberId)
                .orElseThrow(() -> new RuntimeException("That user is not a member of this group."));

        target.setAdmin(true);

        memberRepository.save(target);

        ChatGroup group = groupRepository.findById(groupId).orElseThrow();

        return toDetailDto(group, requesterId);

    }

    @Override
    public GroupDetailDto demoteAdmin(Long groupId, Long requesterId, Long memberId) {

        requireAdmin(groupId, requesterId);

        GroupMember target = memberRepository.findByGroupIdAndUserId(groupId, memberId)
                .orElseThrow(() -> new RuntimeException("That user is not a member of this group."));

        ensureAdminRemainsAfterRemoving(groupId, target);

        target.setAdmin(false);

        memberRepository.save(target);

        ChatGroup group = groupRepository.findById(groupId).orElseThrow();

        return toDetailDto(group, requesterId);

    }

    // ---------------- LEAVE / DELETE ----------------

    @Override
    public void leaveGroup(Long groupId, Long userId) {

        GroupMember membership = memberRepository.findByGroupIdAndUserId(groupId, userId)
                .orElseThrow(() -> new RuntimeException("You are not a member of this group."));

        memberRepository.delete(membership);

        List<GroupMember> remaining = memberRepository.findByGroupIdOrderByJoinedAtAsc(groupId);

        if (remaining.isEmpty()) {

            // last member left -> the group is now orphaned, clean it up entirely
            groupMessageRepository.deleteByGroupId(groupId);

            groupRepository.deleteById(groupId);

            return;

        }

        boolean hasAdmin = remaining.stream().anyMatch(GroupMember::isAdmin);

        if (!hasAdmin) {

            // promote the longest-standing remaining member so the group is never leaderless
            GroupMember promoted = remaining.get(0);

            promoted.setAdmin(true);

            memberRepository.save(promoted);

        }

    }

    @Override
    public void deleteGroup(Long groupId, Long requesterId) {

        // Any member can delete the group (not just group admins) - matches
        // the product decision that group deletion isn't gated behind the
        // admin role, unlike renaming/description/member management.
        requireMember(groupId, requesterId);

        groupMessageRepository.deleteByGroupId(groupId);

        memberRepository.deleteByGroupId(groupId);

        groupRepository.deleteById(groupId);

    }

    @Override
    public boolean isMember(Long groupId, Long userId) {

        return memberRepository.existsByGroupIdAndUserId(groupId, userId);

    }

    @Override
    public List<Long> getMemberIds(Long groupId) {

        return memberRepository.findByGroupIdOrderByJoinedAtAsc(groupId)
                .stream()
                .map(gm -> gm.getUser().getId())
                .collect(Collectors.toList());

    }

    // ---------------- INTERNAL HELPERS ----------------

    private void requireMember(Long groupId, Long userId) {

        if (!memberRepository.existsByGroupIdAndUserId(groupId, userId)) {
            throw new RuntimeException("You are not a member of this group.");
        }

    }

    private void requireAdmin(Long groupId, Long userId) {

        GroupMember membership = memberRepository.findByGroupIdAndUserId(groupId, userId)
                .orElseThrow(() -> new RuntimeException("You are not a member of this group."));

        if (!membership.isAdmin()) {
            throw new RuntimeException("Only group admins can do this.");
        }

    }

    /** Prevents an operation from leaving the group with zero admins. */
    private void ensureAdminRemainsAfterRemoving(Long groupId, GroupMember target) {

        if (!target.isAdmin()) {
            return;
        }

        long adminCount = memberRepository.countByGroupIdAndAdminTrue(groupId);

        if (adminCount <= 1) {
            throw new RuntimeException("The group must have at least one admin.");
        }

    }

    private GroupMemberDto toMemberDto(GroupMember gm) {

        User u = gm.getUser();

        return GroupMemberDto.builder()
                .userId(u.getId())
                .firstName(u.getFirstName())
                .lastName(u.getLastName())
                .email(u.getEmail())
                .profileImage(u.getProfileImage())
                .admin(gm.isAdmin())
                .online(u.isOnline())
                .build();

    }

    private GroupDetailDto toDetailDto(ChatGroup group, Long viewerId) {

        List<GroupMember> members = memberRepository.findByGroupIdOrderByJoinedAtAsc(group.getId());

        boolean youAreAdmin = members.stream()
                .anyMatch(gm -> gm.getUser().getId().equals(viewerId) && gm.isAdmin());

        List<GroupMemberDto> memberDtos = new ArrayList<>();

        for (GroupMember gm : members) {
            memberDtos.add(toMemberDto(gm));
        }

        return GroupDetailDto.builder()
                .id(group.getId())
                .name(group.getName())
                .description(group.getDescription())
                .groupImage(group.getGroupImage())
                .createdById(group.getCreatedBy() != null ? group.getCreatedBy().getId() : null)
                .createdByName(group.getCreatedBy() != null ? group.getCreatedBy().getFirstName() : null)
                .youAreAdmin(youAreAdmin)
                .members(memberDtos)
                .build();

    }

    private GroupSummaryDto toSummaryDto(GroupMember membership, Long userId) {

        ChatGroup group = membership.getGroup();

        int memberCount = memberRepository.findByGroupIdOrderByJoinedAtAsc(group.getId()).size();

        GroupMessage last = groupMessageRepository.findFirstByGroupIdOrderBySentAtDesc(group.getId()).orElse(null);

        String preview = null;
        String lastTime = null;

        if (last != null) {

            if (last.isDeleted()) {
                preview = "This message was deleted";
            } else if (last.getFileUrl() != null) {
                preview = "📎 " + (last.getFileName() != null ? last.getFileName() : "Attachment");
            } else {
                preview = last.getContent();
            }

            lastTime = last.getSentAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"));

        }

        long unread = groupMessageRepository.countUnseen(group.getId(), userId);

        return GroupSummaryDto.builder()
                .id(group.getId())
                .name(group.getName())
                .groupImage(group.getGroupImage())
                .memberCount(memberCount)
                .admin(membership.isAdmin())
                .lastMessagePreview(preview)
                .lastMessageTime(lastTime)
                .unreadCount(unread)
                .build();

    }

}
