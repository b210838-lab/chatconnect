package com.suprith.chatconnect.serviceimpl;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import com.suprith.chatconnect.entity.User;
import com.suprith.chatconnect.repository.UserRepository;
import com.suprith.chatconnect.service.UserStatusService;
import com.suprith.chatconnect.websocket.UserStatusMessage;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UserStatusServiceImpl implements UserStatusService {

    private final UserRepository repository;

    private final SimpMessagingTemplate messagingTemplate;

    @Override
    public void online(String email) {

        User user = repository.findByEmail(email).orElseThrow();

        user.setOnline(true);

        repository.save(user);

        messagingTemplate.convertAndSend(

                "/topic/status",

                UserStatusMessage.builder()

                        .userId(user.getId())

                        .email(user.getEmail())

                        .online(true)

                        .lastSeen("Online")

                        .build()

        );

    }

    @Override
    public void offline(String email) {

        User user = repository.findByEmail(email).orElseThrow();

        user.setOnline(false);

        user.setLastSeen(LocalDateTime.now());

        repository.save(user);

        messagingTemplate.convertAndSend(

                "/topic/status",

                UserStatusMessage.builder()

                        .userId(user.getId())

                        .email(user.getEmail())

                        .online(false)

                        .lastSeen(

                                user.getLastSeen()

                                        .format(

                                                DateTimeFormatter.ofPattern(

                                                        "dd MMM hh:mm a"

                                                )

                                        )

                        )

                        .build()

        );

    }

}