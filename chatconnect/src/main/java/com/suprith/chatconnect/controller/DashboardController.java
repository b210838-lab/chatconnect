package com.suprith.chatconnect.controller;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.suprith.chatconnect.entity.User;
import com.suprith.chatconnect.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
public class DashboardController {

    private final UserRepository userRepository;

    @GetMapping("/dashboard")
    public String dashboard(Authentication authentication,
                            Model model) {

        User currentUser = userRepository
                .findByEmail(authentication.getName())
                .orElseThrow();

        boolean isAdmin = currentUser.getRole() != null && "ADMIN".equals(currentUser.getRole().getName());

        List<User> users = isAdmin
                ? userRepository.findByEmailNot(currentUser.getEmail())
                : userRepository.findChatContactsFor(currentUser.getEmail());

        model.addAttribute("user", currentUser);
        model.addAttribute("users", users);

        return "dashboard";
    }

}