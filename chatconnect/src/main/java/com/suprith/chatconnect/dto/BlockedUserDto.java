package com.suprith.chatconnect.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BlockedUserDto {

    private Long userId;

    private String firstName;

    private String lastName;

    private String profileImage;

    private String blockedAt;

}
