package com.emotion.assistant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("ai_role")
public class AiRole {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** NULL 表示系统预设公共角色 */
    private Long userId;

    private String name;

    private String avatar;

    private String tone;

    private String description;

    private String systemPrompt;

    private Integer isDefault;

    private LocalDateTime createdAt;
}
