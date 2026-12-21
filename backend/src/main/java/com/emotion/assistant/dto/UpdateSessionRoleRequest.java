package com.emotion.assistant.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UpdateSessionRoleRequest {

    @NotNull(message = "roleId 不能为空")
    private Long roleId;
}
