package com.suprith.chatconnect.dto.admin;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One row in the admin "manage groups" table. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminGroupRowDto {

    private Long id;

    private String name;

    private String groupImage;

    private String createdBy;

    private long memberCount;

    private String createdOn;

}
