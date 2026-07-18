package com.suprith.chatconnect.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RenameGroupRequest {

    @NotBlank(message = "Group name is required")
    @Size(max = 100, message = "Group name is too long")
    private String name;

}
