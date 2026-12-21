package com.emotion.assistant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("chat_message")
public class ChatMessage {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long sessionId;

    private Long userId;

    /** USER 或 AI */
    private String sender;

    private String content;

    private String primaryEmotion;

    private String emotionTags;

    private Integer emotionScore;

    private String triggers;

    private String suggestedTopic;

    private LocalDateTime createdAt;
}
