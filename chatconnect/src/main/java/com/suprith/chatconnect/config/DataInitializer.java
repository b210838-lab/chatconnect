package com.suprith.chatconnect.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.suprith.chatconnect.entity.Role;
import com.suprith.chatconnect.entity.User;
import com.suprith.chatconnect.repository.RoleRepository;
import com.suprith.chatconnect.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Bootstraps the ADMIN role and a single default admin account the very first
 * time the app runs against a fresh H2 database. Never touches existing users,
 * roles, or any other data — it only fills in what's missing.
 */
@Configuration
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private static final String DEFAULT_ADMIN_EMAIL = "admin@chatconnect.com";
    private static final String DEFAULT_ADMIN_PASSWORD = "Admin@123";

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {

        Role adminRole = roleRepository.findByName("ADMIN")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ADMIN").build()));

        roleRepository.findByName("USER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("USER").build()));

        boolean anyAdminExists = userRepository.countByRoleName("ADMIN") > 0;

        if (!anyAdminExists && !userRepository.existsByEmail(DEFAULT_ADMIN_EMAIL)) {

            User admin = User.builder()
                    .firstName("Chat")
                    .lastName("Admin")
                    .email(DEFAULT_ADMIN_EMAIL)
                    .password(passwordEncoder.encode(DEFAULT_ADMIN_PASSWORD))
                    .role(adminRole)
                    .build();

            userRepository.save(admin);

            log.info("======================================================");
            log.info(" ChatConnect: default admin account created");
            log.info(" Login:    {}", DEFAULT_ADMIN_EMAIL);
            log.info(" Password: {}", DEFAULT_ADMIN_PASSWORD);
            log.info(" Please change this password after first login.");
            log.info("======================================================");

        }

    }

}
