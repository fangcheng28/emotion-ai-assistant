package com.emotion.assistant.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateSessionRequest {

    /** 可选；为空时自动绑定系统默认角色 */
    private Long roleId;

    /** 可选；为空时默认为“新对话” */
    @Size(max = 100, message = "会话标题不能超过 100 个字符")
    private String title;
}
