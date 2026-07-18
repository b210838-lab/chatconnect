package com.suprith.chatconnect.controller;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.suprith.chatconnect.dto.ConversationMediaDto;
import com.suprith.chatconnect.dto.LinkItemDto;
import com.suprith.chatconnect.dto.MediaItemDto;
import com.suprith.chatconnect.entity.GroupMessage;
import com.suprith.chatconnect.entity.Message;
import com.suprith.chatconnect.entity.User;
import com.suprith.chatconnect.repository.GroupMemberRepository;
import com.suprith.chatconnect.repository.GroupMessageRepository;
import com.suprith.chatconnect.repository.MessageRepository;
import com.suprith.chatconnect.repository.UserRepository;

import lombok.RequiredArgsConstructor;

/**
 * Backs the right-panel Media / Files / Links tabs. Deliberately read-only and
 * additive: it only queries the existing {@link Message} / {@link GroupMessage}
 * tables that the 1-to-1 and group chat features already write to, so nothing
 * about how messages are stored changes.
 */
@RestController
@RequestMapping("/api/media")
@RequiredArgsConstructor
public class MediaRestController {

    // Same "http(s)://..." matcher used to keep the Links tab restricted to
    // messages that actually contain a URL, rather than every text message.
    private static final Pattern URL_PATTERN = Pattern.compile("(https?://[^\\s]+)");

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

    private final MessageRepository messageRepository;

    private final GroupMessageRepository groupMessageRepository;

    private final GroupMemberRepository groupMemberRepository;

    private final UserRepository userRepository;

    private User currentUser(Authentication authentication) {

        return userRepository.findByEmail(authentication.getName()).orElseThrow();

    }

    @GetMapping("/direct/{otherUserId}")
    public ConversationMediaDto directConversationMedia(
            Authentication authentication,
            @PathVariable Long otherUserId
    ) {

        User me = currentUser(authentication);

        User other = userRepository.findById(otherUserId).orElseThrow();

        List<Message> conversation = messageRepository.findConversation(me, other);

        List<MediaItemDto> media = new ArrayList<>();
        List<MediaItemDto> files = new ArrayList<>();
        List<LinkItemDto> links = new ArrayList<>();

        for (Message message : conversation) {

            if (message.isDeleted() || message.getDeletedFor().contains(me.getId())) {
                continue;
            }

            String senderName = message.getSender().getFirstName();

            if (message.getFileUrl() != null) {

                MediaItemDto item = MediaItemDto.builder()
                        .messageId(message.getId())
                        .url(message.getFileUrl())
                        .fileName(message.getFileName())
                        .fileType(message.getFileType())
                        .senderName(senderName)
                        .sentAt(message.getSentAt().format(TIME_FMT))
                        .build();

                if (isVisualMedia(message.getFileType())) {
                    media.add(item);
                } else {
                    files.add(item);
                }

            } else if (message.getContent() != null) {

                extractLink(message.getContent()).ifPresent(url ->
                        links.add(LinkItemDto.builder()
                                .messageId(message.getId())
                                .url(url)
                                .messageText(message.getContent())
                                .senderName(senderName)
                                .sentAt(message.getSentAt().format(TIME_FMT))
                                .build())
                );

            }

        }

        return buildResult(media, files, links);

    }

    @GetMapping("/group/{groupId}")
    public ConversationMediaDto groupConversationMedia(
            Authentication authentication,
            @PathVariable Long groupId
    ) {

        User me = currentUser(authentication);

        if (!groupMemberRepository.existsByGroupIdAndUserId(groupId, me.getId())) {
            throw new RuntimeException("You are not a member of this group.");
        }

        List<GroupMessage> conversation = groupMessageRepository.findByGroupId(groupId);

        List<MediaItemDto> media = new ArrayList<>();
        List<MediaItemDto> files = new ArrayList<>();
        List<LinkItemDto> links = new ArrayList<>();

        for (GroupMessage message : conversation) {

            if (message.isDeleted() || message.getDeletedFor().contains(me.getId())) {
                continue;
            }

            String senderName = message.getSender().getFirstName();

            if (message.getFileUrl() != null) {

                MediaItemDto item = MediaItemDto.builder()
                        .messageId(message.getId())
                        .url(message.getFileUrl())
                        .fileName(message.getFileName())
                        .fileType(message.getFileType())
                        .senderName(senderName)
                        .sentAt(message.getSentAt().format(TIME_FMT))
                        .build();

                if (isVisualMedia(message.getFileType())) {
                    media.add(item);
                } else {
                    files.add(item);
                }

            } else if (message.getContent() != null) {

                extractLink(message.getContent()).ifPresent(url ->
                        links.add(LinkItemDto.builder()
                                .messageId(message.getId())
                                .url(url)
                                .messageText(message.getContent())
                                .senderName(senderName)
                                .sentAt(message.getSentAt().format(TIME_FMT))
                                .build())
                );

            }

        }

        return buildResult(media, files, links);

    }

    // ---------------- INTERNAL ----------------

    private boolean isVisualMedia(String fileType) {

        return fileType != null && (fileType.startsWith("image/") || fileType.startsWith("video/"));

    }

    private java.util.Optional<String> extractLink(String content) {

        Matcher matcher = URL_PATTERN.matcher(content);

        if (matcher.find()) {
            return java.util.Optional.of(matcher.group(1));
        }

        return java.util.Optional.empty();

    }

    /** Most-recent-first, matching how a chat app's info panel is normally read. */
    private ConversationMediaDto buildResult(List<MediaItemDto> media, List<MediaItemDto> files, List<LinkItemDto> links) {

        java.util.Collections.reverse(media);
        java.util.Collections.reverse(files);
        java.util.Collections.reverse(links);

        return ConversationMediaDto.builder()
                .media(media)
                .files(files)
                .links(links)
                .build();

    }

}
