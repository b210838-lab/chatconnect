package com.suprith.chatconnect.dto.request;

import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class UpdateSettingsRequest {

    @Pattern(regexp = "light|dark|system", message = "Invalid theme")
    private String theme;

    private String wallpaper;

    @Pattern(regexp = "small|medium|large", message = "Invalid font size")
    private String fontSize;

    private String language;

    private Boolean notificationSound;

    private Boolean desktopNotifications;

    private Boolean messagePreviewInNotification;

    @Pattern(regexp = "everyone|contacts|nobody", message = "Invalid visibility value")
    private String lastSeenVisibility;

    @Pattern(regexp = "everyone|contacts|nobody", message = "Invalid visibility value")
    private String profilePhotoVisibility;

    @Pattern(regexp = "everyone|contacts|nobody", message = "Invalid visibility value")
    private String aboutVisibility;

    private Boolean readReceiptsEnabled;

}
