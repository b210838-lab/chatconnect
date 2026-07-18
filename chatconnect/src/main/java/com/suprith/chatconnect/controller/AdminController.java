package com.suprith.chatconnect.controller;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.suprith.chatconnect.entity.User;
import com.suprith.chatconnect.repository.UserRepository;

import lombok.RequiredArgsConstructor;

/**
 * Serves the admin dashboard page (/admin/dashboard). The JSON data behind
 * the page is served separately by AdminRestController under /admin/api/**.
 * Access to everything under /admin/** is restricted to ROLE_ADMIN in
 * SecurityConfig.
 */
@Controller
@RequiredArgsConstructor
public class AdminController {

    private final UserRepository userRepository;

    @GetMapping("/admin/dashboard")
    public String dashboard(Authentication authentication, Model model) {

        User currentUser = userRepository.findByEmail(authentication.getName())
                .orElseThrow();

        model.addAttribute("user", currentUser);

        return "admin/dashboard";

    }

}