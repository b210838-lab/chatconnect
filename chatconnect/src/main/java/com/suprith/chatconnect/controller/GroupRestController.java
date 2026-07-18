package com.suprith.chatconnect.controller;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.suprith.chatconnect.dto.GroupDetailDto;
import com.suprith.chatconnect.dto.GroupMessageDto;
import com.suprith.chatconnect.dto.GroupSummaryDto;
import com.suprith.chatconnect.dto.request.AddMembersRequest;
import com.suprith.chatconnect.dto.request.CreateGroupRequest;
import com.suprith.chatconnect.dto.request.RenameGroupRequest;
import com.suprith.chatconnect.dto.request.UpdateDescriptionRequest;
import com.suprith.chatconnect.entity.User;
import com.suprith.chatconnect.repository.UserRepository;
import com.suprith.chatconnect.service.GroupMessageService;
import com.suprith.chatconnect.service.GroupService;
import com.suprith.chatconnect.websocket.GroupEvent;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * REST surface for creating and managing groups. All identity comes from the
 * authenticated session (never trusted from the request body), and every
 * mutating action fans out a {@link GroupEvent} to affected members' personal
 * queue so their sidebar/member list update live without a page refresh.
 */
@RestController
@RequestMapping("/api/groups")
@RequiredArgsConstructor
public class GroupRestController {

    private static final String UPLOAD_DIR = "uploads";

    private final GroupService groupService;

    private final GroupMessageService groupMessageService;

    private final UserRepository userRepository;

    private final SimpMessagingTemplate messagingTemplate;

    private User currentUser(Authentication authentication) {

        return userRepository.findByEmail(authentication.getName()).orElseThrow();

    }

    private void notifyUsers(List<Long> userIds, GroupEvent event) {

        for (Long userId : userIds) {

            userRepository.findById(userId).ifPresent(u ->
                    messagingTemplate.convertAndSendToUser(u.getEmail(), "/queue/groups", event)
            );

        }

    }

    // ---------------- CREATE / READ ----------------

    @PostMapping
    public GroupDetailDto create(Authentication authentication, @Valid @RequestBody CreateGroupRequest request) {

        User me = currentUser(authentication);

        GroupDetailDto group = groupService.createGroup(
                me.getId(), request.getName(), request.getDescription(), request.getMemberIds()
        );

        notifyUsers(
                groupService.getMemberIds(group.getId()),
                GroupEvent.builder()
                        .type("CREATED")
                        .groupId(group.getId())
                        .groupName(group.getName())
                        .actorId(me.getId())
                        .actorName(me.getFirstName())
                        .build()
        );

        return group;

    }

    @GetMapping
    public List<GroupSummaryDto> myGroups(Authentication authentication) {

        return groupService.getMyGroups(currentUser(authentication).getId());

    }

    @GetMapping("/{groupId}")
    public GroupDetailDto detail(Authentication authentication, @PathVariable Long groupId) {

        return groupService.getGroupDetail(groupId, currentUser(authentication).getId());

    }

    @GetMapping("/{groupId}/messages")
    public List<GroupMessageDto> messages(Authentication authentication, @PathVariable Long groupId) {

        return groupMessageService.getConversation(groupId, currentUser(authentication).getId());

    }

    @GetMapping("/{groupId}/messages/search")
    public List<GroupMessageDto> searchMessages(
            Authentication authentication,
            @PathVariable Long groupId,
            @RequestParam("q") String keyword
    ) {

        return groupMessageService.searchConversation(groupId, currentUser(authentication).getId(), keyword);

    }

    @DeleteMapping("/messages/{messageId}/for-me")
    public void deleteForMe(Authentication authentication, @PathVariable Long messageId) {

        groupMessageService.deleteForMe(messageId, currentUser(authentication).getId());

    }

    // ---------------- ADMIN ACTIONS ----------------

    @PutMapping("/{groupId}/rename")
    public GroupDetailDto rename(
            Authentication authentication,
            @PathVariable Long groupId,
            @Valid @RequestBody RenameGroupRequest request
    ) {

        User me = currentUser(authentication);

        GroupDetailDto group = groupService.renameGroup(groupId, me.getId(), request.getName());

        notifyUsers(
                groupService.getMemberIds(groupId),
                GroupEvent.builder().type("RENAMED").groupId(groupId).groupName(group.getName())
                        .actorId(me.getId()).actorName(me.getFirstName()).build()
        );

        return group;

    }

    @PutMapping("/{groupId}/description")
    public GroupDetailDto updateDescription(
            Authentication authentication,
            @PathVariable Long groupId,
            @Valid @RequestBody UpdateDescriptionRequest request
    ) {

        User me = currentUser(authentication);

        GroupDetailDto group = groupService.updateDescription(groupId, me.getId(), request.getDescription());

        notifyUsers(
                groupService.getMemberIds(groupId),
                GroupEvent.builder().type("DESCRIPTION_UPDATED").groupId(groupId).groupName(group.getName())
                        .actorId(me.getId()).actorName(me.getFirstName()).build()
        );

        return group;

    }

    @PostMapping("/{groupId}/image")
    public GroupDetailDto updateImage(
            Authentication authentication,
            @PathVariable Long groupId,
            @RequestParam("file") MultipartFile file
    ) {

        User me = currentUser(authentication);

        if (file.isEmpty()) {
            throw new RuntimeException("No image selected");
        }

        try {

            Path uploadPath = Paths.get(UPLOAD_DIR);

            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }

            String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "group.png";

            int dotIndex = originalName.lastIndexOf('.');

            String extension = dotIndex >= 0 ? originalName.substring(dotIndex) : "";

            String storedName = "grp-" + UUID.randomUUID() + extension;

            Files.copy(file.getInputStream(), uploadPath.resolve(storedName), StandardCopyOption.REPLACE_EXISTING);

            GroupDetailDto group = groupService.updateGroupImage(groupId, me.getId(), "/uploads/" + storedName);

            notifyUsers(
                    groupService.getMemberIds(groupId),
                    GroupEvent.builder().type("IMAGE_UPDATED").groupId(groupId).groupName(group.getName())
                            .actorId(me.getId()).actorName(me.getFirstName()).build()
            );

            return group;

        } catch (IOException e) {

            throw new RuntimeException("Image upload failed: " + e.getMessage());

        }

    }

    @PostMapping("/{groupId}/members")
    public GroupDetailDto addMembers(
            Authentication authentication,
            @PathVariable Long groupId,
            @Valid @RequestBody AddMembersRequest request
    ) {

        User me = currentUser(authentication);

        GroupDetailDto group = groupService.addMembers(groupId, me.getId(), request.getMemberIds());

        notifyUsers(
                groupService.getMemberIds(groupId),
                GroupEvent.builder().type("MEMBER_ADDED").groupId(groupId).groupName(group.getName())
                        .actorId(me.getId()).actorName(me.getFirstName()).build()
        );

        return group;

    }

    @DeleteMapping("/{groupId}/members/{memberId}")
    public GroupDetailDto removeMember(
            Authentication authentication,
            @PathVariable Long groupId,
            @PathVariable Long memberId
    ) {

        User me = currentUser(authentication);

        User target = userRepository.findById(memberId).orElseThrow();

        List<Long> recipientsBeforeRemoval = groupService.getMemberIds(groupId);

        GroupDetailDto group = groupService.removeMember(groupId, me.getId(), memberId);

        notifyUsers(
                recipientsBeforeRemoval,
                GroupEvent.builder().type("MEMBER_REMOVED").groupId(groupId).groupName(group.getName())
                        .actorId(me.getId()).actorName(me.getFirstName())
                        .targetUserId(memberId).targetUserName(target.getFirstName()).build()
        );

        return group;

    }

    @PutMapping("/{groupId}/members/{memberId}/promote")
    public GroupDetailDto promote(
            Authentication authentication,
            @PathVariable Long groupId,
            @PathVariable Long memberId
    ) {

        User me = currentUser(authentication);

        User target = userRepository.findById(memberId).orElseThrow();

        GroupDetailDto group = groupService.promoteToAdmin(groupId, me.getId(), memberId);

        notifyUsers(
                groupService.getMemberIds(groupId),
                GroupEvent.builder().type("PROMOTED").groupId(groupId).groupName(group.getName())
                        .actorId(me.getId()).actorName(me.getFirstName())
                        .targetUserId(memberId).targetUserName(target.getFirstName()).build()
        );

        return group;

    }

    @PutMapping("/{groupId}/members/{memberId}/demote")
    public GroupDetailDto demote(
            Authentication authentication,
            @PathVariable Long groupId,
            @PathVariable Long memberId
    ) {

        User me = currentUser(authentication);

        User target = userRepository.findById(memberId).orElseThrow();

        GroupDetailDto group = groupService.demoteAdmin(groupId, me.getId(), memberId);

        notifyUsers(
                groupService.getMemberIds(groupId),
                GroupEvent.builder().type("DEMOTED").groupId(groupId).groupName(group.getName())
                        .actorId(me.getId()).actorName(me.getFirstName())
                        .targetUserId(memberId).targetUserName(target.getFirstName()).build()
        );

        return group;

    }

    // ---------------- LEAVE / DELETE ----------------

    @PostMapping("/{groupId}/leave")
    public void leave(Authentication authentication, @PathVariable Long groupId) {

        User me = currentUser(authentication);

        List<Long> otherMembers = groupService.getMemberIds(groupId);

        otherMembers.remove(me.getId());

        groupService.leaveGroup(groupId, me.getId());

        notifyUsers(
                otherMembers,
                GroupEvent.builder().type("LEFT").groupId(groupId)
                        .actorId(me.getId()).actorName(me.getFirstName()).build()
        );

    }

    @DeleteMapping("/{groupId}")
    public void delete(Authentication authentication, @PathVariable Long groupId) {

        User me = currentUser(authentication);

        List<Long> members = groupService.getMemberIds(groupId);

        String groupName = groupService.getGroupDetail(groupId, me.getId()).getName();

        groupService.deleteGroup(groupId, me.getId());

        notifyUsers(
                members,
                GroupEvent.builder().type("DELETED").groupId(groupId).groupName(groupName)
                        .actorId(me.getId()).actorName(me.getFirstName()).build()
        );

    }

}
