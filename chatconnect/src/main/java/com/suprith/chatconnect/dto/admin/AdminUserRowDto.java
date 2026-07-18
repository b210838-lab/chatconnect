package com.suprith.chatconnect.dto.admin;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One row in the admin "manage users" table. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminUserRowDto {

    private Long id;

    private String fullName;

    private String email;

    private String profileImage;

    private String role;

    private boolean online;

    private boolean enabled;

    private String lastSeen;

    private String joinedOn;

}
