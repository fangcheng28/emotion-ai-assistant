package com.emotion.assistant.dto;

import lombok.Data;

import java.util.List;

/**
 * 第一步情感诊断的结构化返回结果（DeepSeek JSON 模式输出）
 */
@Data
public class EmotionAnalysisResult {

    /** 主情绪：难过、失落、焦虑、愤怒、疲惫、开心、平静等 */
    private String primaryEmotion;

    /** 细粒度情绪标签列表，如 ["难过", "失落"] */
    private List<String> emotionTags;

    /** 情绪积极度评分 1~10（1极度消极，10极度积极） */
    private Integer emotionScore;

    /** 情绪触发原因或用户提到的兴趣点，如 ["天气冷", "无法跑步", "博主未更新"] */
    private List<String> triggers;

    /** 建议自然引导到的新话题 */
    private String suggestedTopic;
}
