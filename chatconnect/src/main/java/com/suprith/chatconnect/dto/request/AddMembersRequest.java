package com.suprith.chatconnect.dto.request;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
public class AddMembersRequest {

    @NotEmpty(message = "Select at least one member")
    private List<Long> memberIds;

}
