package com.emotion.assistant.controller;

import com.emotion.assistant.common.Result;
import com.emotion.assistant.common.UserContext;
import com.emotion.assistant.dto.EmotionStatsVO;
import com.emotion.assistant.service.EmotionStatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 情绪统计与趋势看板接口
 */
@RestController
@RequestMapping("/api/emotions")
@RequiredArgsConstructor
public class EmotionStatsController {

    private final EmotionStatsService emotionStatsService;

    @GetMapping("/stats")
    public Result<EmotionStatsVO> getEmotionStats(
            @RequestParam(value = "days", required = false, defaultValue = "7") Integer days) {
        Long userId = UserContext.getUserId();
        return Result.ok(emotionStatsService.getStats(userId, days));
    }
}
