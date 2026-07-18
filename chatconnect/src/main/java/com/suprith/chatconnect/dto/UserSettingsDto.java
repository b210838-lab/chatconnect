package com.suprith.chatconnect.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserSettingsDto {

    private String theme;

    private String wallpaper;

    private String fontSize;

    private String language;

    private boolean notificationSound;

    private boolean desktopNotifications;

    private boolean messagePreviewInNotification;

    private String lastSeenVisibility;

    private String profilePhotoVisibility;

    private String aboutVisibility;

    private boolean readReceiptsEnabled;

}
