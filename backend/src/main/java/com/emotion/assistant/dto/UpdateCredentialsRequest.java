package com.emotion.assistant.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateCredentialsRequest {

    @Size(min = 3, max = 30, message = "用户名长度需在 3~30 个字符之间")
    private String username;

    @Size(min = 6, max = 30, message = "密码长度需在 6~30 个字符之间")
    private String password;
}
