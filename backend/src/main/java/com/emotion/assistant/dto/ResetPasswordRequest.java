package com.emotion.assistant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ResetPasswordRequest {

    @NotBlank(message = "请输入用户名")
    private String username;

    @NotBlank(message = "请输入新密码")
    @Size(min = 6, max = 30, message = "新密码长度需在 6~30 个字符之间")
    private String newPassword;

    @NotBlank(message = "请再次输入新密码")
    private String confirmPassword;

    @NotBlank(message = "请输入验证码")
    @Size(min = 6, max = 6, message = "验证码为 6 位字母或数字")
    private String code;
}
