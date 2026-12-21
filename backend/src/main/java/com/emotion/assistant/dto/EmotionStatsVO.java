package com.emotion.assistant.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 个人情绪统计与趋势看板响应 DTO
 */
@Data
public class EmotionStatsVO {

    /** 统计天数（1~90，默认 7） */
    private Integer days;

    /** 统计周期内有效情绪记录总数 */
    private Integer totalRecords;

    /** 周期内平均情绪积极度评分（1~10，保留 1 位小数；无记录时为 null） */
    private Double averageScore;

    /** 最高频主情绪（无记录时为 null） */
    private String dominantEmotion;

    /** 主情绪分布（用于饼图/柱状图） */
    private List<EmotionDistributionItem> distribution;

    /** 每日情绪趋势（日期连续补全，用于折线图） */
    private List<DailyTrendItem> dailyTrend;

    /** 高频情绪诱因 Top 5（用于标签榜/词云） */
    private List<TriggerCountItem> topTriggers;

    /** 近期情绪日记摘要（最多 10 条，按时间倒序） */
    private List<RecentEmotionItem> recentRecords;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EmotionDistributionItem {
        private String emotion;
        private Integer count;
        private Double percentage;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DailyTrendItem {
        /** yyyy-MM-dd */
        private String date;
        /** 当天平均分；当天无记录时为 null */
        private Double avgScore;
        /** 当天记录数 */
        private Integer count;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TriggerCountItem {
        private String trigger;
        private Integer count;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecentEmotionItem {
        private Long messageId;
        private Long sessionId;
        private String contentSnippet;
        private String primaryEmotion;
        private List<String> emotionTags;
        private Integer emotionScore;
        private List<String> triggers;
        private LocalDateTime createdAt;
    }
}
