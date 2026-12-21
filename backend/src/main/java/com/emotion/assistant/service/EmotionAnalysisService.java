package com.emotion.assistant.service;

import com.emotion.assistant.client.DeepSeekClient;
import com.emotion.assistant.dto.DeepSeekMessage;
import com.emotion.assistant.dto.EmotionAnalysisResult;
import com.emotion.assistant.entity.ChatMessage;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 阶段一：情绪分析服务（带最近 2~3 条上下文感知 + 异常降级兜底）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmotionAnalysisService {

    private static final int EMOTION_CONTEXT_LIMIT = 3;

    private static final String EMOTION_SYSTEM_PROMPT = """
            你是一位专业的中文情绪识别与心理共情分析师。
            请结合给定的近期对话上下文，重点分析用户【最新一句话】的情绪状态，并严格返回合法的 JSON 对象（不要输出任何额外说明或 Markdown 标记）。
            JSON 字段定义如下：
            {
              "primaryEmotion": "主情绪，优先从【开心、平静、期待、感动、难过、失落、焦虑、愤怒、疲惫、委屈、孤独】中选择一个最贴切的词",
              "emotionTags": ["1到3个细粒度情绪标签"],
              "emotionScore": 1到10之间的整数（1表示极度消极，5表示平静中性，10表示极度积极开心）,
              "triggers": ["1到3个导致该情绪的具体原因或用户提到的兴趣点/事件，没有则为空数组"],
              "suggestedTopic": "一句简短、自然、温和的话题引导建议，用于在共情后帮助用户舒缓情绪或延伸交流"
            }
            """;

    private final DeepSeekClient deepSeekClient;
    private final ObjectMapper objectMapper;

    /**
     * 分析用户情绪；任何调用或解析失败均自动降级为默认中性情绪，不中断主对话
     */
    public EmotionAnalysisResult analyze(String currentUserMessage, List<ChatMessage> recentMessages) {
        try {
            List<DeepSeekMessage> promptMessages = buildPromptMessages(currentUserMessage, recentMessages);
            String rawJson = deepSeekClient.chatCompletionJson(promptMessages);
            String cleanedJson = stripMarkdownCodeFence(rawJson);
            EmotionAnalysisResult parsed = objectMapper.readValue(cleanedJson, EmotionAnalysisResult.class);
            return normalize(parsed);
        } catch (Exception e) {
            log.warn("情绪分析失败，已降级为默认中性情绪。原因: {}", e.getMessage());
            return defaultFallback();
        }
    }

    private List<DeepSeekMessage> buildPromptMessages(String currentUserMessage, List<ChatMessage> recentMessages) {
        List<DeepSeekMessage> messages = new ArrayList<>();
        messages.add(new DeepSeekMessage("system", EMOTION_SYSTEM_PROMPT));

        StringBuilder userPrompt = new StringBuilder();
        if (recentMessages != null && !recentMessages.isEmpty()) {
            int start = Math.max(0, recentMessages.size() - EMOTION_CONTEXT_LIMIT);
            List<ChatMessage> snippet = recentMessages.subList(start, recentMessages.size());
            userPrompt.append("【近期对话上下文】\n");
            for (ChatMessage msg : snippet) {
                String speaker = "USER".equalsIgnoreCase(msg.getSender()) ? "用户" : "助手";
                userPrompt.append(speaker).append("：").append(msg.getContent()).append("\n");
            }
            userPrompt.append("\n");
        }
        userPrompt.append("【用户最新一句话】\n").append(currentUserMessage);

        messages.add(new DeepSeekMessage("user", userPrompt.toString()));
        return messages;
    }

    private String stripMarkdownCodeFence(String text) {
        if (text == null) {
            return "";
        }
        String trimmed = text.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline > 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        return trimmed.trim();
    }

    private EmotionAnalysisResult normalize(EmotionAnalysisResult result) {
        if (result == null) {
            return defaultFallback();
        }
        if (result.getPrimaryEmotion() == null || result.getPrimaryEmotion().isBlank()) {
            result.setPrimaryEmotion("平静");
        }
        if (result.getEmotionTags() == null || result.getEmotionTags().isEmpty()) {
            result.setEmotionTags(List.of(result.getPrimaryEmotion()));
        }
        int score = result.getEmotionScore() == null ? 5 : result.getEmotionScore();
        result.setEmotionScore(Math.max(1, Math.min(10, score)));

        if (result.getTriggers() == null) {
            result.setTriggers(Collections.emptyList());
        }
        if (result.getSuggestedTopic() == null || result.getSuggestedTopic().isBlank()) {
            result.setSuggestedTopic("聊聊你现在最想倾诉的事情");
        }
        return result;
    }

    private EmotionAnalysisResult defaultFallback() {
        EmotionAnalysisResult fallback = new EmotionAnalysisResult();
        fallback.setPrimaryEmotion("平静");
        fallback.setEmotionTags(List.of("平静"));
        fallback.setEmotionScore(5);
        fallback.setTriggers(Collections.emptyList());
        fallback.setSuggestedTopic("聊聊你今天过得怎么样");
        return fallback;
    }
}
