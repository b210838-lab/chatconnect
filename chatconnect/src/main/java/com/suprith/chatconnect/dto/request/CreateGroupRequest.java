package com.suprith.chatconnect.dto.request;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateGroupRequest {

    @NotBlank(message = "Group name is required")
    @Size(max = 100, message = "Group name is too long")
    private String name;

    @Size(max = 500, message = "Description is too long")
    private String description;

    @NotEmpty(message = "Select at least one member")
    private List<Long> memberIds;

}
