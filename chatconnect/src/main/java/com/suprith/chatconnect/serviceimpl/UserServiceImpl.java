package com.suprith.chatconnect.serviceimpl;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.suprith.chatconnect.dto.request.RegisterRequest;
import com.suprith.chatconnect.entity.Role;
import com.suprith.chatconnect.entity.User;
import com.suprith.chatconnect.repository.RoleRepository;
import com.suprith.chatconnect.repository.UserRepository;
import com.suprith.chatconnect.service.UserService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;

    private final RoleRepository roleRepository;

    private final PasswordEncoder passwordEncoder;

    @Override
    public void register(RegisterRequest request) {

        String normalizedEmail = request.getEmail().trim().toLowerCase();

        if(userRepository.existsByEmail(normalizedEmail)){

            throw new RuntimeException("Email already exists.");

        }

        String normalizedPhone = (request.getPhone() == null || request.getPhone().isBlank())
                ? null
                : request.getPhone().trim();

        if (normalizedPhone != null && userRepository.existsByPhone(normalizedPhone)) {

            throw new RuntimeException("Phone number already in use.");

        }

        Role role = roleRepository.findByName("USER")
                .orElseGet(() -> {

                    Role newRole = Role.builder()
                            .name("USER")
                            .build();

                    return roleRepository.save(newRole);

                });

        User user = User.builder()

                .firstName(request.getFirstName())

                .lastName(request.getLastName())

                .email(normalizedEmail)

                .phone(normalizedPhone)

                .password(passwordEncoder.encode(request.getPassword()))

                .role(role)

                .build();

        userRepository.save(user);

    }

}