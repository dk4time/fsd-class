package com.fsd.approvalworkflow.user.search;

import com.fsd.approvalworkflow.common.validation.ValueOfEnum;
import com.fsd.approvalworkflow.user.model.Role;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/** Query parameters of GET /api/admin/users. All optional. */
public record UserSearchParams(

        @Schema(description = "USER, REVIEWER or ADMIN")
        @ValueOfEnum(enumClass = Role.class)
        String role,

        @Schema(description = "true = active accounts only, false = inactive only")
        Boolean active,

        @Schema(description = "Part of the name or email, any case")
        @Size(max = 60, message = "Search text can be at most 60 characters")
        String q) {
}
