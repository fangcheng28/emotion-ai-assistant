package com.emotion.assistant.client;

import com.emotion.assistant.common.BusinessException;
import com.emotion.assistant.dto.DeepSeekMessage;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * DeepSeek OpenAI 兼容接口客户端（支持 JSON 非流式调用与 SSE 流式调用）
 */
@Slf4j
@Component
public class DeepSeekClient {

    private static final String CHAT_COMPLETIONS_PATH = "/v1/chat/completions";
    private static final ParameterizedTypeReference<ServerSentEvent<String>> SSE_TYPE =
            new ParameterizedTypeReference<>() {};

    private final WebClient deepseekWebClient;
    private final ObjectMapper objectMapper;
    private final String model;
    private final String apiKey;

    public DeepSeekClient(
            @Qualifier("deepseekWebClient") WebClient deepseekWebClient,
            ObjectMapper objectMapper,
            @Value("${app.deepseek.model:deepseek-chat}") String model,
            @Value("${app.deepseek.api-key:}") String apiKey) {
        this.deepseekWebClient = deepseekWebClient;
        this.objectMapper = objectMapper;
        this.model = model;
        this.apiKey = apiKey;
    }

    public boolean isApiKeyConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    /**
     * 非流式调用（JSON 模式），用于阶段一情绪分析
     */
    public String chatCompletionJson(List<DeepSeekMessage> messages) {
        ensureApiKey();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", messages);
        body.put("temperature", 0.2);
        body.put("stream", false);
        body.put("response_format", Map.of("type", "json_object"));

        String rawResponse = deepseekWebClient.post()
                .uri(CHAT_COMPLETIONS_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body)
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(25))
                .block();

        if (rawResponse == null || rawResponse.isBlank()) {
            throw new IllegalStateException("DeepSeek 返回空响应");
        }

        try {
            JsonNode root = objectMapper.readTree(rawResponse);
            JsonNode contentNode = root.path("choices").path(0).path("message").path("content");
            if (contentNode.isMissingNode() || contentNode.isNull()) {
                throw new IllegalStateException("DeepSeek 响应缺少 choices[0].message.content");
            }
            return contentNode.asText();
        } catch (Exception e) {
            throw new IllegalStateException("解析 DeepSeek JSON 响应失败: " + e.getMessage(), e);
        }
    }

    /**
     * 流式调用（SSE 模式），用于阶段二共情回复
     */
    public Flux<String> streamChatCompletion(List<DeepSeekMessage> messages) {
        ensureApiKey();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", messages);
        body.put("temperature", 0.8);
        body.put("stream", true);

        return deepseekWebClient.post()
                .uri(CHAT_COMPLETIONS_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .bodyValue(body)
                .retrieve()
                .bodyToFlux(SSE_TYPE)
                .timeout(Duration.ofSeconds(60))
                .mapNotNull(ServerSentEvent::data)
                .takeUntil(data -> "[DONE]".equals(data.trim()))
                .filter(data -> !data.isBlank() && !"[DONE]".equals(data.trim()))
                .mapNotNull(this::extractDeltaContent)
                .filter(delta -> !delta.isEmpty());
    }

    private String extractDeltaContent(String jsonData) {
        try {
            JsonNode root = objectMapper.readTree(jsonData);
            JsonNode contentNode = root.path("choices").path(0).path("delta").path("content");
            if (contentNode.isMissingNode() || contentNode.isNull()) {
                return null;
            }
            return contentNode.asText();
        } catch (Exception e) {
            log.warn("忽略无法解析的 DeepSeek 流式片段: {}", jsonData);
            return null;
        }
    }

    private void ensureApiKey() {
        if (!isApiKeyConfigured()) {
            throw new BusinessException(500, "未配置 DeepSeek API Key，请在 application-local.yaml 中配置 app.deepseek.api-key");
        }
    }
}
