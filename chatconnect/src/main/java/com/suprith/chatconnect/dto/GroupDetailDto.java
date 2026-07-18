package com.suprith.chatconnect.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GroupDetailDto {

    private Long id;

    private String name;

    private String description;

    private String groupImage;

    private Long createdById;

    private String createdByName;

    private boolean youAreAdmin;

    private List<GroupMemberDto> members;

}
