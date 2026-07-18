package com.suprith.chatconnect.controller;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.suprith.chatconnect.dto.BlockedUserDto;
import com.suprith.chatconnect.dto.UserResponse;
import com.suprith.chatconnect.dto.UserSettingsDto;
import com.suprith.chatconnect.dto.request.UpdateSettingsRequest;
import com.suprith.chatconnect.entity.User;
import com.suprith.chatconnect.repository.UserRepository;
import com.suprith.chatconnect.service.BlockService;
import com.suprith.chatconnect.service.UserSettingsService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class SettingsRestController {

    private final UserRepository userRepository;

    private final UserSettingsService userSettingsService;

    private final BlockService blockService;

    private final com.suprith.chatconnect.repository.ReportedUserRepository reportedUserRepository;

    private static final String UPLOAD_DIR = "uploads";

    private User currentUser(Authentication authentication) {

        return userRepository.findByEmail(authentication.getName()).orElseThrow();

    }

    @PostMapping("/api/me/update")
    public ResponseEntity<?> updateProfile(

            Authentication authentication,

            @RequestParam("firstName") String firstName,

            @RequestParam("lastName") String lastName,

            @RequestParam(value = "about", required = false) String about,

            @RequestParam(value = "phone", required = false) String phone,

            @RequestParam(value = "profileImage", required = false) MultipartFile profileImage

    ) {

        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow();

        user.setFirstName(firstName.trim());

        user.setLastName(lastName.trim());

        if (about != null) {

            user.setAbout(about.trim());

        }

        if (phone != null) {

            String trimmedPhone = phone.trim();

            if (trimmedPhone.isEmpty()) {

                user.setPhone(null);

            } else {

                var conflict = userRepository.findByPhone(trimmedPhone)
                        .filter(existing -> !existing.getId().equals(user.getId()));

                if (conflict.isPresent()) {
                    return ResponseEntity.badRequest().body("Phone number already in use.");
                }

                user.setPhone(trimmedPhone);

            }

        }

        if (profileImage != null && !profileImage.isEmpty()) {

            try {

                Path uploadPath = Paths.get(UPLOAD_DIR);

                if (!Files.exists(uploadPath)) {

                    Files.createDirectories(uploadPath);

                }

                String originalName = Path.of(
                        profileImage.getOriginalFilename() != null
                                ? profileImage.getOriginalFilename()
                                : "dp"
                ).getFileName().toString();

                String extension = "";

                int dotIndex = originalName.lastIndexOf('.');

                if (dotIndex >= 0) {

                    extension = originalName.substring(dotIndex);

                }

                String storedName = "dp-" + UUID.randomUUID() + extension;

                Path targetPath = uploadPath.resolve(storedName);

                Files.copy(
                        profileImage.getInputStream(),
                        targetPath,
                        StandardCopyOption.REPLACE_EXISTING
                );

                user.setProfileImage("/uploads/" + storedName);

            } catch (IOException e) {

                return ResponseEntity.internalServerError()
                        .body("Failed to save profile picture: " + e.getMessage());

            }

        }

        userRepository.save(user);

        return ResponseEntity.ok(UserResponse.builder()

                .id(user.getId())

                .firstName(user.getFirstName())

                .lastName(user.getLastName())

                .email(user.getEmail())

                .profileImage(user.getProfileImage())

                .about(user.getAbout())

                .phone(user.getPhone())

                .build());

    }

    // ==================== SETTINGS (appearance / notifications / privacy) ====================

    @GetMapping("/api/settings")
    public UserSettingsDto getSettings(Authentication authentication) {

        return userSettingsService.getSettings(currentUser(authentication).getId());

    }

    @PutMapping("/api/settings")
    public UserSettingsDto updateSettings(Authentication authentication, @Valid @RequestBody UpdateSettingsRequest request) {

        return userSettingsService.updateSettings(currentUser(authentication).getId(), request);

    }

    @PostMapping("/api/settings/wallpaper")
    public ResponseEntity<?> uploadWallpaper(
            Authentication authentication,
            @RequestParam("file") MultipartFile file
    ) {

        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body("No image selected");
        }

        try {

            Path uploadPath = Paths.get(UPLOAD_DIR);

            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }

            String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "wallpaper.png";

            int dotIndex = originalName.lastIndexOf('.');

            String extension = dotIndex >= 0 ? originalName.substring(dotIndex) : "";

            String storedName = "wallpaper-" + UUID.randomUUID() + extension;

            Files.copy(file.getInputStream(), uploadPath.resolve(storedName), StandardCopyOption.REPLACE_EXISTING);

            String url = "/uploads/" + storedName;

            UpdateSettingsRequest request = new UpdateSettingsRequest();
            request.setWallpaper(url);

            userSettingsService.updateSettings(currentUser(authentication).getId(), request);

            return ResponseEntity.ok(java.util.Map.of("wallpaper", url));

        } catch (IOException e) {

            return ResponseEntity.internalServerError().body("Failed to upload wallpaper: " + e.getMessage());

        }

    }

    // ==================== BLOCKED USERS ====================

    @GetMapping("/api/settings/blocked")
    public List<BlockedUserDto> getBlockedUsers(Authentication authentication) {

        return blockService.getBlockedUsers(currentUser(authentication).getId());

    }

    @PostMapping("/api/users/{userId}/block")
    public void blockUser(Authentication authentication, @PathVariable Long userId) {

        blockService.block(currentUser(authentication).getId(), userId);

    }

    @DeleteMapping("/api/users/{userId}/block")
    public void unblockUser(Authentication authentication, @PathVariable Long userId) {

        blockService.unblock(currentUser(authentication).getId(), userId);

    }

    @GetMapping("/api/users/{userId}/blocked-status")
    public boolean isBlocked(Authentication authentication, @PathVariable Long userId) {

        return blockService.isBlocked(currentUser(authentication).getId(), userId);

    }

    // ==================== REPORT USER ====================

    @PostMapping("/api/users/{userId}/report")
    public void reportUser(
            Authentication authentication,
            @PathVariable Long userId,
            @RequestParam(value = "reason", required = false) String reason
    ) {

        User reporter = currentUser(authentication);

        User reported = userRepository.findById(userId).orElseThrow();

        reportedUserRepository.save(com.suprith.chatconnect.entity.ReportedUser.builder()
                .reporter(reporter)
                .reported(reported)
                .reason(reason)
                .build());

    }

}
