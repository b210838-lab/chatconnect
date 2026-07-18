package com.suprith.chatconnect.controller;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.suprith.chatconnect.dto.UserResponse;
import com.suprith.chatconnect.entity.User;
import com.suprith.chatconnect.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class UserRestController {

    private final UserRepository userRepository;

    @GetMapping("/api/me")
    public UserResponse currentUser(Authentication authentication){

        User user = userRepository
                .findByEmail(authentication.getName())
                .orElseThrow();

        return UserResponse.builder()

                .id(user.getId())

                .firstName(user.getFirstName())

                .lastName(user.getLastName())

                .email(user.getEmail())

                .profileImage(user.getProfileImage())

                .about(user.getAbout())

                .phone(user.getPhone())

                .build();

    }

}