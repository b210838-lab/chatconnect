package com.suprith.chatconnect.serviceimpl;

import org.springframework.stereotype.Service;

import com.suprith.chatconnect.dto.UserSettingsDto;
import com.suprith.chatconnect.dto.request.UpdateSettingsRequest;
import com.suprith.chatconnect.entity.User;
import com.suprith.chatconnect.entity.UserSettings;
import com.suprith.chatconnect.repository.UserRepository;
import com.suprith.chatconnect.repository.UserSettingsRepository;
import com.suprith.chatconnect.service.UserSettingsService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UserSettingsServiceImpl implements UserSettingsService {

    private final UserSettingsRepository repository;

    private final UserRepository userRepository;

    @Override
    public UserSettingsDto getSettings(Long userId) {

        return toDto(getOrCreate(userId));

    }

    @Override
    public UserSettingsDto updateSettings(Long userId, UpdateSettingsRequest request) {

        UserSettings settings = getOrCreate(userId);

        if (request.getTheme() != null) settings.setTheme(request.getTheme());
        if (request.getWallpaper() != null) settings.setWallpaper(request.getWallpaper());
        if (request.getFontSize() != null) settings.setFontSize(request.getFontSize());
        if (request.getLanguage() != null) settings.setLanguage(request.getLanguage());
        if (request.getNotificationSound() != null) settings.setNotificationSound(request.getNotificationSound());
        if (request.getDesktopNotifications() != null) settings.setDesktopNotifications(request.getDesktopNotifications());
        if (request.getMessagePreviewInNotification() != null) settings.setMessagePreviewInNotification(request.getMessagePreviewInNotification());
        if (request.getLastSeenVisibility() != null) settings.setLastSeenVisibility(request.getLastSeenVisibility());
        if (request.getProfilePhotoVisibility() != null) settings.setProfilePhotoVisibility(request.getProfilePhotoVisibility());
        if (request.getAboutVisibility() != null) settings.setAboutVisibility(request.getAboutVisibility());
        if (request.getReadReceiptsEnabled() != null) settings.setReadReceiptsEnabled(request.getReadReceiptsEnabled());

        return toDto(repository.save(settings));

    }

    private UserSettings getOrCreate(Long userId) {

        return repository.findByUserId(userId).orElseGet(() -> {

            User user = userRepository.findById(userId).orElseThrow();

            return repository.save(UserSettings.builder().user(user).build());

        });

    }

    private UserSettingsDto toDto(UserSettings s) {

        return UserSettingsDto.builder()
                .theme(s.getTheme())
                .wallpaper(s.getWallpaper())
                .fontSize(s.getFontSize())
                .language(s.getLanguage())
                .notificationSound(s.isNotificationSound())
                .desktopNotifications(s.isDesktopNotifications())
                .messagePreviewInNotification(s.isMessagePreviewInNotification())
                .lastSeenVisibility(s.getLastSeenVisibility())
                .profilePhotoVisibility(s.getProfilePhotoVisibility())
                .aboutVisibility(s.getAboutVisibility())
                .readReceiptsEnabled(s.isReadReceiptsEnabled())
                .build();

    }

}
