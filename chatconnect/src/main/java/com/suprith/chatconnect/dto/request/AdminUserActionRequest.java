package com.suprith.chatconnect.dto.request;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Body for admin actions on a user: enable/disable or promote/demote role. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AdminUserActionRequest {

    /** "ENABLE", "DISABLE", "PROMOTE" (make ADMIN), or "DEMOTE" (make USER) */
    private String action;

}
