package com.suprith.chatconnect.serviceimpl;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.suprith.chatconnect.dto.admin.AdminActivityDto;
import com.suprith.chatconnect.dto.admin.AdminGroupRowDto;
import com.suprith.chatconnect.dto.admin.AdminReportRowDto;
import com.suprith.chatconnect.dto.admin.AdminStatsDto;
import com.suprith.chatconnect.dto.admin.AdminUserRowDto;
import com.suprith.chatconnect.entity.ChatGroup;
import com.suprith.chatconnect.entity.Message;
import com.suprith.chatconnect.entity.ReportedUser;
import com.suprith.chatconnect.entity.Role;
import com.suprith.chatconnect.entity.User;
import com.suprith.chatconnect.repository.BlockedUserRepository;
import com.suprith.chatconnect.repository.ChatGroupRepository;
import com.suprith.chatconnect.repository.GroupMemberRepository;
import com.suprith.chatconnect.repository.GroupMessageRepository;
import com.suprith.chatconnect.repository.MessageRepository;
import com.suprith.chatconnect.repository.ReportedUserRepository;
import com.suprith.chatconnect.repository.RoleRepository;
import com.suprith.chatconnect.repository.UserRepository;
import com.suprith.chatconnect.service.AdminService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AdminServiceImpl implements AdminService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");
    private static final String ADMIN_ROLE = "ADMIN";
    private static final String USER_ROLE = "USER";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final MessageRepository messageRepository;
    private final GroupMessageRepository groupMessageRepository;
    private final ChatGroupRepository chatGroupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final ReportedUserRepository reportedUserRepository;
    private final BlockedUserRepository blockedUserRepository;
    private final com.suprith.chatconnect.repository.UserSettingsRepository userSettingsRepository;

    @Override
    public AdminStatsDto getStats() {

        LocalDateTime startOfToday = LocalDateTime.of(LocalDateTime.now().toLocalDate(), LocalTime.MIDNIGHT);

        long directMessagesToday = messageRepository.countBySentAtAfter(startOfToday);
        long groupMessagesToday = groupMessageRepository.countBySentAtAfter(startOfToday);

        return AdminStatsDto.builder()
                .totalUsers(userRepository.count())
                .onlineUsers(userRepository.countByOnlineTrue())
                .disabledUsers(userRepository.countByEnabledFalse())
                .newUsersToday(userRepository.countByCreatedAtAfter(startOfToday))
                .totalGroups(chatGroupRepository.count())
                .newGroupsToday(chatGroupRepository.countByCreatedAtAfter(startOfToday))
                .totalDirectMessages(messageRepository.count())
                .totalGroupMessages(groupMessageRepository.count())
                .messagesToday(directMessagesToday + groupMessagesToday)
                .blockedRelationships(blockedUserRepository.count())
                .openReports(reportedUserRepository.count())
                .adminCount(userRepository.countByRoleName(ADMIN_ROLE))
                .build();

    }

    @Override
    public List<AdminUserRowDto> listUsers(String search) {

        List<User> users = userRepository.findAllWithRoleOrderByCreatedAtDesc();

        String keyword = search == null ? "" : search.trim().toLowerCase();

        return users.stream()
                .filter(u -> keyword.isEmpty()
                        || (u.getFirstName() + " " + u.getLastName()).toLowerCase().contains(keyword)
                        || u.getEmail().toLowerCase().contains(keyword))
                .map(this::toUserRow)
                .collect(Collectors.toList());

    }

    @Override
    public List<AdminGroupRowDto> listGroups() {

        return chatGroupRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(this::toGroupRow)
                .collect(Collectors.toList());

    }

    @Override
    public List<AdminReportRowDto> listReports() {

        return reportedUserRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(this::toReportRow)
                .collect(Collectors.toList());

    }

    @Override
    public List<AdminActivityDto> recentActivity(int limit) {

        List<AdminActivityDto> activity = new ArrayList<>();

        for (User u : userRepository.findAllWithRoleOrderByCreatedAtDesc()
                .stream().limit(limit).collect(Collectors.toList())) {

            activity.add(AdminActivityDto.builder()
                    .type("USER_JOINED")
                    .icon("fa-user-plus")
                    .description((u.getFirstName() + " " + u.getLastName()).trim() + " joined ChatConnect")
                    .timestamp(u.getCreatedAt())
                    .timeAgo(timeAgo(u.getCreatedAt()))
                    .build());

        }

        for (ChatGroup g : chatGroupRepository.findAllByOrderByCreatedAtDesc()
                .stream().limit(limit).collect(Collectors.toList())) {

            String creator = g.getCreatedBy() == null ? "Someone"
                    : (g.getCreatedBy().getFirstName() + " " + g.getCreatedBy().getLastName()).trim();

            activity.add(AdminActivityDto.builder()
                    .type("GROUP_CREATED")
                    .icon("fa-users")
                    .description(creator + " created the group \"" + g.getName() + "\"")
                    .timestamp(g.getCreatedAt())
                    .timeAgo(timeAgo(g.getCreatedAt()))
                    .build());

        }

        for (ReportedUser r : reportedUserRepository.findAllByOrderByCreatedAtDesc()
                .stream().limit(limit).collect(Collectors.toList())) {

            activity.add(AdminActivityDto.builder()
                    .type("USER_REPORTED")
                    .icon("fa-flag")
                    .description(safeName(r.getReporter()) + " reported " + safeName(r.getReported()))
                    .timestamp(r.getCreatedAt())
                    .timeAgo(timeAgo(r.getCreatedAt()))
                    .build());

        }

        for (Message m : messageRepository.findRecent(PageRequest.of(0, limit))) {

            activity.add(AdminActivityDto.builder()
                    .type("MESSAGE_SENT")
                    .icon("fa-message")
                    .description(safeName(m.getSender()) + " messaged " + safeName(m.getReceiver()))
                    .timestamp(m.getSentAt())
                    .timeAgo(timeAgo(m.getSentAt()))
                    .build());

        }

        return activity.stream()
                .filter(a -> a.getTimestamp() != null)
                .sorted(Comparator.comparing(AdminActivityDto::getTimestamp).reversed())
                .limit(limit)
                .collect(Collectors.toList());

    }

    @Override
    public void performUserAction(Long actingAdminId, Long targetUserId, String action) {

        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new RuntimeException("User not found."));

        switch (action == null ? "" : action.toUpperCase()) {

            case "ENABLE" -> target.setEnabled(true);

            case "DISABLE" -> {

                if (target.getId().equals(actingAdminId)) {
                    throw new RuntimeException("You cannot disable your own account.");
                }

                target.setEnabled(false);

            }

            case "PROMOTE" -> target.setRole(getOrCreateRole(ADMIN_ROLE));

            case "DEMOTE" -> {

                if (target.getId().equals(actingAdminId)) {
                    throw new RuntimeException("You cannot demote your own account.");
                }

                if (userRepository.countByRoleName(ADMIN_ROLE) <= 1) {
                    throw new RuntimeException("At least one admin must remain.");
                }

                target.setRole(getOrCreateRole(USER_ROLE));

            }

            default -> throw new RuntimeException("Unknown action: " + action);

        }

        userRepository.save(target);

    }

    @Override
    @Transactional
    public void deleteUser(Long actingAdminId, Long targetUserId) {

        if (targetUserId.equals(actingAdminId)) {
            throw new RuntimeException("You cannot delete your own account.");
        }

        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new RuntimeException("User not found."));

        boolean targetIsAdmin = target.getRole() != null && ADMIN_ROLE.equals(target.getRole().getName());

        if (targetIsAdmin && userRepository.countByRoleName(ADMIN_ROLE) <= 1) {
            throw new RuntimeException("At least one admin must remain.");
        }

        // Direct (1-to-1) messages sent or received by this user.
        messageRepository.deleteAll(messageRepository.findBySenderIdOrReceiverId(targetUserId));

        // Group messages this user sent.
        groupMessageRepository.deleteAll(groupMessageRepository.findBySenderId(targetUserId));

        // Their membership in any groups.
        groupMemberRepository.deleteByUserId(targetUserId);

        // Groups they created are kept, just detached from the deleted account.
        chatGroupRepository.clearCreatedBy(targetUserId);

        // Blocks in either direction.
        blockedUserRepository.deleteByBlockerId(targetUserId);
        blockedUserRepository.deleteByBlockedId(targetUserId);

        // Reports in either direction.
        reportedUserRepository.deleteByReporterId(targetUserId);
        reportedUserRepository.deleteByReportedId(targetUserId);

        // Personal settings row.
        userSettingsRepository.findByUserId(targetUserId).ifPresent(userSettingsRepository::delete);

        userRepository.delete(target);

    }

    @Override
    public void deleteGroup(Long groupId) {

        groupMessageRepository.deleteByGroupId(groupId);

        groupMemberRepository.deleteByGroupId(groupId);

        chatGroupRepository.deleteById(groupId);

    }

    @Override
    public void dismissReport(Long reportId) {

        reportedUserRepository.deleteById(reportId);

    }

    // ---------------- HELPERS ----------------

    private Role getOrCreateRole(String name) {

        return roleRepository.findByName(name)
                .orElseGet(() -> roleRepository.save(Role.builder().name(name).build()));

    }

    private AdminUserRowDto toUserRow(User u) {

        return AdminUserRowDto.builder()
                .id(u.getId())
                .fullName((u.getFirstName() + " " + u.getLastName()).trim())
                .email(u.getEmail())
                .profileImage(u.getProfileImage())
                .role(u.getRole() != null ? u.getRole().getName() : USER_ROLE)
                .online(u.isOnline())
                .enabled(u.isEnabled())
                .lastSeen(u.getLastSeen() != null ? u.getLastSeen().format(DATE_FMT) : "-")
                .joinedOn(u.getCreatedAt() != null ? u.getCreatedAt().format(DATE_FMT) : "-")
                .build();

    }

    private AdminGroupRowDto toGroupRow(ChatGroup g) {

        return AdminGroupRowDto.builder()
                .id(g.getId())
                .name(g.getName())
                .groupImage(g.getGroupImage())
                .createdBy(g.getCreatedBy() != null
                        ? (g.getCreatedBy().getFirstName() + " " + g.getCreatedBy().getLastName()).trim()
                        : "Unknown")
                .memberCount(groupMemberRepository.countByGroupId(g.getId()))
                .createdOn(g.getCreatedAt() != null ? g.getCreatedAt().format(DATE_FMT) : "-")
                .build();

    }

    private AdminReportRowDto toReportRow(ReportedUser r) {

        return AdminReportRowDto.builder()
                .id(r.getId())
                .reportedUserId(r.getReported() != null ? r.getReported().getId() : null)
                .reporterName(safeName(r.getReporter()))
                .reportedName(safeName(r.getReported()))
                .reason(r.getReason())
                .reportedOn(r.getCreatedAt() != null ? r.getCreatedAt().format(DATE_FMT) : "-")
                .reportedUserEnabled(r.getReported() != null && r.getReported().isEnabled())
                .build();

    }

    private String safeName(User u) {

        return u == null ? "Unknown" : (u.getFirstName() + " " + u.getLastName()).trim();

    }

    private String timeAgo(LocalDateTime time) {

        if (time == null) {
            return "";
        }

        Duration diff = Duration.between(time, LocalDateTime.now());

        long minutes = diff.toMinutes();

        if (minutes < 1) return "just now";
        if (minutes < 60) return minutes + "m ago";

        long hours = diff.toHours();
        if (hours < 24) return hours + "h ago";

        long days = diff.toDays();
        if (days < 7) return days + "d ago";

        return time.format(DATE_FMT);

    }

}
