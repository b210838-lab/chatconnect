package com.suprith.chatconnect.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import com.suprith.chatconnect.security.CustomUserDetailsService;
import com.suprith.chatconnect.security.LoginSuccessHandler;
import com.suprith.chatconnect.security.LogoutSuccess;

import lombok.RequiredArgsConstructor;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final CustomUserDetailsService userDetailsService;

    private final LoginSuccessHandler loginSuccessHandler;

    private final LogoutSuccess logoutSuccess;

    @Bean
    public PasswordEncoder passwordEncoder() {

        return new BCryptPasswordEncoder();

    }

    @Bean
    public AuthenticationProvider authenticationProvider() {

        DaoAuthenticationProvider provider =
                new DaoAuthenticationProvider();

        provider.setUserDetailsService(userDetailsService);

        provider.setPasswordEncoder(passwordEncoder());

        return provider;

    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        http

                .csrf(csrf -> csrf.disable())

                .headers(headers ->
                        headers.frameOptions(frame ->
                                frame.disable()))

                .authorizeHttpRequests(auth -> auth

                        .requestMatchers(

                                "/",

                                "/login",

                                "/register",

                                "/css/**",

                                "/js/**",

                                "/images/**",

                                "/uploads/**",

                                "/webjars/**",

                                "/chat/**",

                                "/h2-console/**"

                        ).permitAll()

                        .requestMatchers(

                                "/admin/**"

                        ).hasRole("ADMIN")

                        .anyRequest()

                        .authenticated()

                )

                .formLogin(login -> login

                        .loginPage("/login")

                        .loginProcessingUrl("/login")

                        .successHandler(loginSuccessHandler)

                        .failureUrl("/login?error")

                        .permitAll()

                )

                .logout(logout -> logout

                        .logoutUrl("/logout")

                        .logoutSuccessHandler(logoutSuccess)

                        .permitAll()

                )

                .authenticationProvider(authenticationProvider());

        return http.build();

    }

}