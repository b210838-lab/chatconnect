package com.suprith.chatconnect.dto.admin;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One row in the admin "reported users" table. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminReportRowDto {

    private Long id;

    private Long reportedUserId;

    private String reporterName;

    private String reportedName;

    private String reason;

    private String reportedOn;

    private boolean reportedUserEnabled;

}
