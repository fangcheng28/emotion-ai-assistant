package com.emotion.assistant.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DeepSeek / OpenAI 兼容协议单条消息结构
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DeepSeekMessage {

    /** system / user / assistant */
    private String role;

    private String content;
}
