package com.suprith.chatconnect.security;

import java.io.IOException;

import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import org.springframework.stereotype.Component;

import com.suprith.chatconnect.service.UserStatusService;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class LogoutSuccess implements LogoutSuccessHandler {

    private final UserStatusService userStatusService;

    @Override
    public void onLogoutSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication)
            throws IOException, ServletException {

        if(authentication != null){

            userStatusService.offline(authentication.getName());

        }

        response.sendRedirect("/login?logout");

    }

}