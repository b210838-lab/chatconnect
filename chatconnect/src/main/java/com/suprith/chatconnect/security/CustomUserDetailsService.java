package com.suprith.chatconnect.security;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.suprith.chatconnect.entity.User;
import com.suprith.chatconnect.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository repository;

    @Override
    public UserDetails loadUserByUsername(String rawIdentifier)
            throws UsernameNotFoundException {

        String identifier = rawIdentifier == null ? null : rawIdentifier.trim();

        System.out.println("========== LOGIN ==========");
        System.out.println("Identifier : " + identifier);

        User user;

        if (identifier != null && identifier.matches("^[+]?[0-9]{7,15}$")) {

            // looks like a phone number, not an email - try phone first
            user = repository.findByPhone(identifier)
                    .orElseGet(() -> repository.findByEmail(identifier == null ? null : identifier.toLowerCase())
                            .orElseThrow(() -> {
                                System.out.println("USER NOT FOUND");
                                return new UsernameNotFoundException("User not found");
                            }));

        } else {

            String email = identifier == null ? null : identifier.toLowerCase();

            user = repository.findByEmail(email)
                    .orElseThrow(() -> {
                        System.out.println("USER NOT FOUND");
                        return new UsernameNotFoundException("User not found");
                    });

        }

        System.out.println("USER FOUND : " + user.getEmail());
        System.out.println("PASSWORD : " + user.getPassword());

        return new CustomUserDetails(user);
    }
}