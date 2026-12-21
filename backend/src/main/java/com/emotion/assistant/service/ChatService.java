package com.emotion.assistant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.emotion.assistant.client.DeepSeekClient;
import com.emotion.assistant.common.BusinessException;
import com.emotion.assistant.dto.ChatSendRequest;
import com.emotion.assistant.dto.DeepSeekMessage;
import com.emotion.assistant.dto.EmotionAnalysisResult;
import com.emotion.assistant.entity.AiRole;
import com.emotion.assistant.entity.ChatMessage;
import com.emotion.assistant.entity.ChatSession;
import com.emotion.assistant.mapper.AiRoleMapper;
import com.emotion.assistant.mapper.ChatMessageMapper;
import com.emotion.assistant.mapper.ChatSessionMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.Disposable;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 核心聊天编排服务：阶段一情绪分析 + 阶段二共情流式回复（SSE）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatService {

    private static final long SSE_TIMEOUT_MS = 180_000L;
    private static final String DEFAULT_SESSION_TITLE = "新对话";
    private static final int AUTO_TITLE_MAX_LEN = 10;

    private final ChatSessionService chatSessionService;
    private final AiRoleService aiRoleService;
    private final EmotionAnalysisService emotionAnalysisService;
    private final DeepSeekClient deepSeekClient;
    private final ChatSessionMapper chatSessionMapper;
    private final ChatMessageMapper chatMessageMapper;
    private final AiRoleMapper aiRoleMapper;
    private final ObjectMapper objectMapper;

    @Value("${app.deepseek.context-window-size:10}")
    private int contextWindowSize;

    /**
     * 流式发送消息并返回 SSE 连接
     */
    public SseEmitter streamChat(Long userId, ChatSendRequest request) {
        if (!deepSeekClient.isApiKeyConfigured()) {
            throw new BusinessException(500, "未配置 DeepSeek API Key，请在 application-local.yaml 中配置 app.deepseek.api-key");
        }

        // 1. 在主线程完成会话归属校验与角色加载（校验失败直接走全局异常处理返回 JSON 错误）
        ChatSession session = chatSessionService.getOwnedSessionOrThrow(userId, request.getSessionId());
        AiRole role = session.getRoleId() != null ? aiRoleMapper.selectById(session.getRoleId()) : null;
        if (role == null) {
            role = aiRoleService.getDefaultRole();
        }
        String userContent = request.getContent().trim();

        // 2. 创建 SSE 连接，并注册断开/超时回调以立刻取消上游大模型订阅（节省 Token）
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        AtomicBoolean disconnected = new AtomicBoolean(false);
        AtomicReference<Disposable> streamRef = new AtomicReference<>();

        Runnable cancelUpstream = () -> {
            disconnected.set(true);
            Disposable disposable = streamRef.getAndSet(null);
            if (disposable != null && !disposable.isDisposed()) {
                disposable.dispose();
                log.info("客户端已断开 SSE 连接，已取消上游 DeepSeek 流订阅。sessionId={}", session.getId());
            }
        };
        emitter.onCompletion(cancelUpstream);
        emitter.onTimeout(() -> {
            log.warn("SSE 连接超时，sessionId={}", session.getId());
            cancelUpstream.run();
            emitter.complete();
        });
        emitter.onError(ex -> {
            log.warn("SSE 连接异常关闭，sessionId={}, 原因={}", session.getId(), ex.getMessage());
            cancelUpstream.run();
        });

        // 3. 异步执行双阶段编排，不阻塞 Tomcat 工作线程
        AiRole finalRole = role;
        CompletableFuture.runAsync(() ->
                executeTwoStageChat(userId, session, finalRole, userContent, emitter, disconnected, streamRef)
        );

        return emitter;
    }

    private void executeTwoStageChat(
            Long userId,
            ChatSession session,
            AiRole role,
            String userContent,
            SseEmitter emitter,
            AtomicBoolean disconnected,
            AtomicReference<Disposable> streamRef) {
        try {
            // 读取最近 N 条历史消息（先按倒序查 LIMIT N，再反转为时间正序）
            List<ChatMessage> recentMessages = loadRecentMessages(session.getId(), contextWindowSize);

            // ========== 阶段一：情绪分析（带最近 3 条上下文 + 降级兜底） ==========
            EmotionAnalysisResult emotion = emotionAnalysisService.analyze(userContent, recentMessages);
            if (disconnected.get()) {
                return;
            }

            // 落库用户消息（附带情绪诊断结果）
            ChatMessage userMsg = saveUserMessage(userId, session.getId(), userContent, emotion);

            // 若会话仍为默认标题“新对话”，自动截取用户第一句话前 10 个字作为标题
            String updatedTitle = updateSessionMetaIfNeeded(session, userContent);

            // 推送 event: emotion 给前端渲染情绪卡片
            Map<String, Object> emotionPayload = new LinkedHashMap<>();
            emotionPayload.put("userMessageId", userMsg.getId());
            emotionPayload.put("sessionTitle", updatedTitle);
            emotionPayload.put("emotion", emotion);
            if (!sendEvent(emitter, disconnected, "emotion", emotionPayload)) {
                return;
            }

            // ========== 阶段二：组装动态 Prompt 并流式回复 ==========
            List<DeepSeekMessage> chatMessages = buildChatMessages(role, emotion, recentMessages, userContent);
            StringBuilder fullReply = new StringBuilder();

            Disposable disposable = deepSeekClient.streamChatCompletion(chatMessages).subscribe(
                    delta -> {
                        if (disconnected.get()) {
                            Disposable d = streamRef.getAndSet(null);
                            if (d != null && !d.isDisposed()) {
                                d.dispose();
                            }
                            return;
                        }
                        fullReply.append(delta);
                        sendEvent(emitter, disconnected, "delta", Map.of("content", delta));
                    },
                    err -> {
                        if (!disconnected.get()) {
                            log.error("DeepSeek 流式对话失败，sessionId={}", session.getId(), err);
                            sendEvent(emitter, disconnected, "error", Map.of("message", "AI 回复生成失败，请稍后重试"));
                            safeComplete(emitter);
                        }
                    },
                    () -> {
                        if (disconnected.get()) {
                            return;
                        }
                        String aiContent = fullReply.toString();
                        Long aiMessageId = null;
                        if (!aiContent.isBlank()) {
                            ChatMessage aiMsg = saveAiMessage(userId, session.getId(), aiContent);
                            aiMessageId = aiMsg.getId();
                            touchSessionUpdatedAt(session);
                        }
                        Map<String, Object> donePayload = new LinkedHashMap<>();
                        donePayload.put("aiMessageId", aiMessageId);
                        donePayload.put("sessionTitle", updatedTitle);
                        sendEvent(emitter, disconnected, "done", donePayload);
                        safeComplete(emitter);
                    }
            );
            streamRef.set(disposable);

            // 若在设置 streamRef 前客户端就已经断开，立刻补一次取消
            if (disconnected.get() && !disposable.isDisposed()) {
                disposable.dispose();
            }
        } catch (Exception e) {
            log.error("对话编排异常，sessionId={}", session.getId(), e);
            if (!disconnected.get()) {
                sendEvent(emitter, disconnected, "error", Map.of("message", "对话服务异常：" + e.getMessage()));
                safeComplete(emitter);
            }
        }
    }

    private List<ChatMessage> loadRecentMessages(Long sessionId, int limit) {
        int safeLimit = Math.max(1, limit);
        List<ChatMessage> latestDesc = chatMessageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getSessionId, sessionId)
                .orderByDesc(ChatMessage::getId)
                .last("LIMIT " + safeLimit));
        Collections.reverse(latestDesc);
        return latestDesc;
    }

    private ChatMessage saveUserMessage(Long userId, Long sessionId, String content, EmotionAnalysisResult emotion) {
        ChatMessage msg = new ChatMessage();
        msg.setSessionId(sessionId);
        msg.setUserId(userId);
        msg.setSender("USER");
        msg.setContent(content);
        msg.setPrimaryEmotion(emotion.getPrimaryEmotion());
        msg.setEmotionTags(toJsonArray(emotion.getEmotionTags()));
        msg.setEmotionScore(emotion.getEmotionScore());
        msg.setTriggers(toJsonArray(emotion.getTriggers()));
        msg.setSuggestedTopic(emotion.getSuggestedTopic());
        msg.setCreatedAt(LocalDateTime.now());
        chatMessageMapper.insert(msg);
        return msg;
    }

    private ChatMessage saveAiMessage(Long userId, Long sessionId, String content) {
        ChatMessage msg = new ChatMessage();
        msg.setSessionId(sessionId);
        msg.setUserId(userId);
        msg.setSender("AI");
        msg.setContent(content);
        msg.setCreatedAt(LocalDateTime.now());
        chatMessageMapper.insert(msg);
        return msg;
    }

    private String updateSessionMetaIfNeeded(ChatSession session, String firstUserMessage) {
        String title = session.getTitle();
        if (title == null || title.isBlank() || DEFAULT_SESSION_TITLE.equals(title.trim())) {
            String compact = firstUserMessage.replaceAll("\\s+", " ").trim();
            title = compact.length() > AUTO_TITLE_MAX_LEN
                    ? compact.substring(0, AUTO_TITLE_MAX_LEN)
                    : compact;
            session.setTitle(title);
        }
        session.setUpdatedAt(LocalDateTime.now());
        chatSessionMapper.updateById(session);
        return session.getTitle();
    }

    private void touchSessionUpdatedAt(ChatSession session) {
        session.setUpdatedAt(LocalDateTime.now());
        chatSessionMapper.updateById(session);
    }

    private List<DeepSeekMessage> buildChatMessages(
            AiRole role,
            EmotionAnalysisResult emotion,
            List<ChatMessage> recentMessages,
            String currentUserContent) {
        List<DeepSeekMessage> messages = new ArrayList<>();

        String triggersText = (emotion.getTriggers() == null || emotion.getTriggers().isEmpty())
                ? "暂未明确"
                : String.join("、", emotion.getTriggers());
        String tagsText = (emotion.getEmotionTags() == null || emotion.getEmotionTags().isEmpty())
                ? emotion.getPrimaryEmotion()
                : String.join("、", emotion.getEmotionTags());

        String dynamicSystemPrompt = """
                %s

                【语气风格】
                %s

                【系统实时情绪洞察（仅供你内部参考，请勿生硬复述分数或标签）】
                - 用户当前主情绪：%s（细粒度：%s）
                - 情绪积极度评分：%d / 10
                - 可能的情绪诱因/关注点：%s
                - 建议温和延伸的话题：%s

                【回复原则】
                1. 先真诚接纳并共情用户当下的感受，不要急着讲大道理或说教。
                2. 如果用户情绪偏低落（评分 <= 4），重点给予温暖陪伴，并在合适时机轻柔引导到上述建议话题或用户感兴趣的话题。
                3. 始终保持你的人设与语气，回复自然、有温度、像真朋友聊天，篇幅适中。
                """.formatted(
                role.getSystemPrompt(),
                role.getTone(),
                emotion.getPrimaryEmotion(),
                tagsText,
                emotion.getEmotionScore(),
                triggersText,
                emotion.getSuggestedTopic()
        );

        messages.add(new DeepSeekMessage("system", dynamicSystemPrompt));

        for (ChatMessage msg : recentMessages) {
            String msgRole = "USER".equalsIgnoreCase(msg.getSender()) ? "user" : "assistant";
            messages.add(new DeepSeekMessage(msgRole, msg.getContent()));
        }
        messages.add(new DeepSeekMessage("user", currentUserContent));
        return messages;
    }

    private boolean sendEvent(SseEmitter emitter, AtomicBoolean disconnected, String eventName, Object payload) {
        if (disconnected.get()) {
            return false;
        }
        try {
            emitter.send(SseEmitter.event()
                    .name(eventName)
                    .data(payload, MediaType.APPLICATION_JSON));
            return true;
        } catch (IOException | IllegalStateException e) {
            disconnected.set(true);
            log.debug("发送 SSE 事件 [{}] 失败（客户端可能已断开）: {}", eventName, e.getMessage());
            return false;
        }
    }

    private void safeComplete(SseEmitter emitter) {
        try {
            emitter.complete();
        } catch (Exception ignored) {
        }
    }

    private String toJsonArray(List<String> list) {
        try {
            return objectMapper.writeValueAsString(list == null ? Collections.emptyList() : list);
        } catch (JsonProcessingException e) {
            return "[]";
        }
    }
}
