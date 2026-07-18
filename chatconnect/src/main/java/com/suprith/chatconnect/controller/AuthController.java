package com.suprith.chatconnect.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

import com.suprith.chatconnect.dto.request.RegisterRequest;
import com.suprith.chatconnect.service.UserService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;

    @GetMapping("/")
    public String home() {

        return "index";

    }

    @GetMapping("/login")
    public String login() {

        return "auth/login";

    }

    @GetMapping("/register")
    public String register(Model model) {

        model.addAttribute("registerRequest", new RegisterRequest());

        return "auth/register";

    }

    @PostMapping("/register")
    public String saveUser(
            @Valid @ModelAttribute("registerRequest") RegisterRequest request,
            BindingResult result,
            Model model
    ) {

        if (result.hasErrors()) {

            return "auth/register";

        }

        try {

            userService.register(request);

            return "redirect:/login?success";

        }

        catch (RuntimeException e) {

            model.addAttribute("error", e.getMessage());

            return "auth/register";

        }

    }

}