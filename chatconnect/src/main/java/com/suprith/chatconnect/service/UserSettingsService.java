package com.suprith.chatconnect.service;

import com.suprith.chatconnect.dto.UserSettingsDto;
import com.suprith.chatconnect.dto.request.UpdateSettingsRequest;

public interface UserSettingsService {

    /** Returns the user's settings, creating a default row on first access. */
    UserSettingsDto getSettings(Long userId);

    UserSettingsDto updateSettings(Long userId, UpdateSettingsRequest request);

}
