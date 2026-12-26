package com.emotion.assistant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateProfileRequest {

    @NotBlank(message = "昵称不能为空")
    @Size(min = 1, max = 50, message = "昵称长度需在 1~50 个字符之间")
    private String nickname;

    @Size(max = 600000, message = "头像图片过大，请重新上传")
    private String avatar;

    @Size(max = 15, message = "个性签名不能超过 15 个字")
    private String signature;

    private Boolean showSignature;
}
