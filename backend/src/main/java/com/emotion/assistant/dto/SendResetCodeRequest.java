package com.emotion.assistant.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SendResetCodeRequest {

    @NotBlank(message = "请输入用户名")
    private String username;
}
