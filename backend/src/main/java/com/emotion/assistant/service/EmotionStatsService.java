package com.emotion.assistant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.emotion.assistant.common.BusinessException;
import com.emotion.assistant.dto.EmotionStatsVO;
import com.emotion.assistant.dto.EmotionStatsVO.DailyTrendItem;
import com.emotion.assistant.dto.EmotionStatsVO.EmotionDistributionItem;
import com.emotion.assistant.dto.EmotionStatsVO.RecentEmotionItem;
import com.emotion.assistant.dto.EmotionStatsVO.TriggerCountItem;
import com.emotion.assistant.entity.ChatMessage;
import com.emotion.assistant.mapper.ChatMessageMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 情绪统计与趋势分析服务
 */
@Service
@RequiredArgsConstructor
public class EmotionStatsService {

    private static final int DEFAULT_DAYS = 7;
    private static final int MIN_DAYS = 1;
    private static final int MAX_DAYS = 90;
    private static final int TOP_TRIGGER_LIMIT = 5;
    private static final int RECENT_RECORD_LIMIT = 10;
    private static final int SNIPPET_MAX_LEN = 40;
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;

    private final ChatMessageMapper chatMessageMapper;
    private final ObjectMapper objectMapper;

    public EmotionStatsVO getStats(Long userId, Integer daysParam) {
        int days = daysParam == null ? DEFAULT_DAYS : daysParam;
        if (days < MIN_DAYS || days > MAX_DAYS) {
            throw new BusinessException(400, "查询天数 days 必须在 1 到 90 之间");
        }

        LocalDate today = LocalDate.now();
        LocalDate startDate = today.minusDays(days - 1L);
        LocalDateTime startDateTime = startDate.atStartOfDay();

        // 命中 idx_user_emotion (user_id, sender, created_at) 联合索引，避免多表 JOIN
        List<ChatMessage> rawMessages = chatMessageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getUserId, userId)
                .eq(ChatMessage::getSender, "USER")
                .ge(ChatMessage::getCreatedAt, startDateTime)
                .orderByDesc(ChatMessage::getCreatedAt)
                .orderByDesc(ChatMessage::getId));

        List<ChatMessage> validMessages = rawMessages.stream()
                .filter(m -> m.getPrimaryEmotion() != null || m.getEmotionScore() != null)
                .toList();

        EmotionStatsVO vo = new EmotionStatsVO();
        vo.setDays(days);
        vo.setTotalRecords(validMessages.size());

        // 1. 平均情绪分
        List<Integer> scores = validMessages.stream()
                .map(ChatMessage::getEmotionScore)
                .filter(s -> s != null)
                .toList();
        vo.setAverageScore(scores.isEmpty() ? null : roundOneDecimal(
                scores.stream().mapToInt(Integer::intValue).average().orElse(0.0)
        ));

        // 2. 主情绪分布 & 最高频主情绪
        Map<String, Integer> emotionCounter = new HashMap<>();
        for (ChatMessage msg : validMessages) {
            if (msg.getPrimaryEmotion() != null && !msg.getPrimaryEmotion().isBlank()) {
                String emotion = msg.getPrimaryEmotion().trim();
                emotionCounter.merge(emotion, 1, Integer::sum);
            }
        }
        int emotionTotal = emotionCounter.values().stream().mapToInt(Integer::intValue).sum();
        List<EmotionDistributionItem> distribution = emotionCounter.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .map(e -> new EmotionDistributionItem(
                        e.getKey(),
                        e.getValue(),
                        emotionTotal == 0 ? 0.0 : roundOneDecimal(e.getValue() * 100.0 / emotionTotal)
                ))
                .toList();
        vo.setDistribution(distribution);
        vo.setDominantEmotion(distribution.isEmpty() ? null : distribution.get(0).getEmotion());

        // 3. 每日情绪趋势（连续补全 startDate ~ today 共 days 天）
        Map<LocalDate, List<ChatMessage>> groupedByDate = validMessages.stream()
                .filter(m -> m.getCreatedAt() != null)
                .collect(Collectors.groupingBy(m -> m.getCreatedAt().toLocalDate(), LinkedHashMap::new, Collectors.toList()));

        List<DailyTrendItem> dailyTrend = new ArrayList<>(days);
        for (int i = 0; i < days; i++) {
            LocalDate date = startDate.plusDays(i);
            List<ChatMessage> dayList = groupedByDate.getOrDefault(date, Collections.emptyList());
            List<Integer> dayScores = dayList.stream()
                    .map(ChatMessage::getEmotionScore)
                    .filter(s -> s != null)
                    .toList();
            Double dayAvg = dayScores.isEmpty() ? null : roundOneDecimal(
                    dayScores.stream().mapToInt(Integer::intValue).average().orElse(0.0)
            );
            dailyTrend.add(new DailyTrendItem(date.format(DATE_FMT), dayAvg, dayList.size()));
        }
        vo.setDailyTrend(dailyTrend);

        // 4. 高频情绪诱因 Top 5
        Map<String, Integer> triggerCounter = new HashMap<>();
        for (ChatMessage msg : validMessages) {
            for (String trigger : parseStringList(msg.getTriggers())) {
                triggerCounter.merge(trigger, 1, Integer::sum);
            }
        }
        List<TriggerCountItem> topTriggers = triggerCounter.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(TOP_TRIGGER_LIMIT)
                .map(e -> new TriggerCountItem(e.getKey(), e.getValue()))
                .toList();
        vo.setTopTriggers(topTriggers);

        // 5. 近期情绪日记摘要（最多 10 条，时间倒序）
        List<RecentEmotionItem> recentRecords = validMessages.stream()
                .limit(RECENT_RECORD_LIMIT)
                .map(m -> new RecentEmotionItem(
                        m.getId(),
                        m.getSessionId(),
                        buildSnippet(m.getContent()),
                        m.getPrimaryEmotion(),
                        parseStringList(m.getEmotionTags()),
                        m.getEmotionScore(),
                        parseStringList(m.getTriggers()),
                        m.getCreatedAt()
                ))
                .toList();
        vo.setRecentRecords(recentRecords);

        return vo;
    }

    /**
     * 兼容解析 JSON 数组（如 ["天气冷","没更新"]）与逗号分隔字符串（如 天气冷,没更新）
     */
    private List<String> parseStringList(String raw) {
        if (raw == null || raw.isBlank()) {
            return Collections.emptyList();
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("[")) {
            try {
                List<String> parsed = objectMapper.readValue(trimmed, new TypeReference<>() {});
                return parsed == null ? Collections.emptyList() : parsed.stream()
                        .filter(s -> s != null && !s.isBlank())
                        .map(String::trim)
                        .toList();
            } catch (Exception ignored) {
                // 解析失败时降级按逗号拆分
            }
        }
        return Arrays.stream(trimmed.split("[,，、]"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private String buildSnippet(String content) {
        if (content == null) {
            return "";
        }
        String compact = content.replaceAll("\\s+", " ").trim();
        return compact.length() > SNIPPET_MAX_LEN
                ? compact.substring(0, SNIPPET_MAX_LEN) + "..."
                : compact;
    }

    private double roundOneDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
