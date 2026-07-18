package com.suprith.chatconnect.security;

import java.security.Principal;

import org.springframework.lang.NonNull;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import com.suprith.chatconnect.repository.GroupMemberRepository;
import com.suprith.chatconnect.repository.UserRepository;

import lombok.RequiredArgsConstructor;

/**
 * Stops a connected websocket client from subscribing to another group's
 * live topic ("/topic/group.{id}") unless they are actually a member of
 * that group. Without this, any authenticated user could guess a group id
 * and silently listen in on that group's messages, since the simple broker
 * has no built-in per-destination authorization.
 */
@Component
@RequiredArgsConstructor
public class GroupSubscriptionInterceptor implements ChannelInterceptor {

    private static final String GROUP_TOPIC_PREFIX = "/topic/group.";

    private final GroupMemberRepository groupMemberRepository;

    private final UserRepository userRepository;

    @Override
    public Message<?> preSend(@NonNull Message<?> message, @NonNull MessageChannel channel) {

        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor == null || accessor.getCommand() != StompCommand.SUBSCRIBE) {
            return message;
        }

        String destination = accessor.getDestination();

        if (destination == null || !destination.startsWith(GROUP_TOPIC_PREFIX)) {
            return message;
        }

        Principal user = accessor.getUser();

        if (user == null) {
            return null; // no authenticated session -> drop the subscription
        }

        Long groupId;

        try {
            groupId = Long.parseLong(destination.substring(GROUP_TOPIC_PREFIX.length()));
        } catch (NumberFormatException e) {
            return null;
        }

        return userRepository.findByEmail(user.getName())
                .filter(u -> groupMemberRepository.existsByGroupIdAndUserId(groupId, u.getId()))
                .map(u -> message)
                .orElse(null); // not a member -> silently drop the SUBSCRIBE frame

    }

}
