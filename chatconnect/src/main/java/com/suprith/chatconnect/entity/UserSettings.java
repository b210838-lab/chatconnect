package com.suprith.chatconnect.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One row per user, holding everything under the Settings screen (appearance,
 * notifications, privacy, language). Kept as its own table - rather than new
 * columns on {@link User} - so the existing users table is never touched.
 */
@Entity
@Table(name = "user_settings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserSettings {

    @Id
    private Long userId;

    @OneToOne(fetch = FetchType.LAZY)
    @MapsId
    @JoinColumn(name = "user_id")
    private User user;

    // ---- appearance ----

    @Builder.Default
    @Column(length = 20)
    private String theme = "light"; // light | dark | system

    @Builder.Default
    @Column(length = 255)
    private String wallpaper = "default"; // preset key, or an /uploads/... url

    @Builder.Default
    @Column(length = 20)
    private String fontSize = "medium"; // small | medium | large

    @Builder.Default
    @Column(length = 10)
    private String language = "en";

    // ---- notifications ----

    @Builder.Default
    private boolean notificationSound = true;

    @Builder.Default
    private boolean desktopNotifications = true;

    @Builder.Default
    private boolean messagePreviewInNotification = true;

    // ---- privacy ----

    @Builder.Default
    @Column(length = 20)
    private String lastSeenVisibility = "everyone"; // everyone | contacts | nobody

    @Builder.Default
    @Column(length = 20)
    private String profilePhotoVisibility = "everyone";

    @Builder.Default
    @Column(length = 20)
    private String aboutVisibility = "everyone";

    @Builder.Default
    private boolean readReceiptsEnabled = true;

}
