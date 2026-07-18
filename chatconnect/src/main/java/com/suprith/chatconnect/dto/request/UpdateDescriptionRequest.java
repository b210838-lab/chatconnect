package com.suprith.chatconnect.dto.request;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateDescriptionRequest {

    @Size(max = 500, message = "Description is too long")
    private String description;

}
