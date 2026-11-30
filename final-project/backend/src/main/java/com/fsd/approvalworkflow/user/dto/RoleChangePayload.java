package com.fsd.approvalworkflow.user.dto;

import com.fsd.approvalworkflow.common.validation.ValueOfEnum;
import com.fsd.approvalworkflow.user.model.Role;

import jakarta.validation.constraints.NotBlank;

public record RoleChangePayload(
        @NotBlank(message = "role is required") @ValueOfEnum(enumClass = Role.class) String role) {
}
