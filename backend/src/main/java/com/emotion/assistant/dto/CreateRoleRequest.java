package com.emotion.assistant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateRoleRequest {

    @NotBlank(message = "角色名称不能为空")
    @Size(max = 50, message = "角色名称不能超过 50 个字符")
    private String name;

    /** 预设标识或压缩后的 Base64 图片（可选） */
    private String avatar;

    @NotBlank(message = "语气关键词不能为空")
    @Size(max = 100, message = "语气关键词不能超过 100 个字符")
    private String tone;

    @Size(max = 255, message = "角色简介不能超过 255 个字符")
    private String description;

    @NotBlank(message = "角色设定（System Prompt）不能为空")
    @Size(max = 2000, message = "角色设定不能超过 2000 个字符")
    private String systemPrompt;
}
