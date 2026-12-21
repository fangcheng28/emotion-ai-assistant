package com.emotion.assistant.controller;

import com.emotion.assistant.common.Result;
import com.emotion.assistant.common.UserContext;
import com.emotion.assistant.dto.ChatSessionVO;
import com.emotion.assistant.dto.CreateSessionRequest;
import com.emotion.assistant.dto.UpdateSessionRoleRequest;
import com.emotion.assistant.entity.ChatMessage;
import com.emotion.assistant.service.ChatSessionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 聊天会话与历史消息查询接口
 */
@RestController
@RequestMapping("/api/sessions")
@RequiredArgsConstructor
public class ChatSessionController {

    private final ChatSessionService chatSessionService;

    @GetMapping
    public Result<List<ChatSessionVO>> listSessions() {
        Long userId = UserContext.getUserId();
        return Result.ok(chatSessionService.listSessions(userId));
    }

    @PostMapping
    public Result<ChatSessionVO> createSession(@Valid @RequestBody(required = false) CreateSessionRequest req) {
        Long userId = UserContext.getUserId();
        return Result.ok(chatSessionService.createSession(userId, req));
    }

    @PutMapping("/{id}/role")
    public Result<ChatSessionVO> switchSessionRole(@PathVariable("id") Long sessionId,
                                                   @Valid @RequestBody UpdateSessionRoleRequest req) {
        Long userId = UserContext.getUserId();
        return Result.ok(chatSessionService.updateSessionRole(userId, sessionId, req.getRoleId()));
    }

    @DeleteMapping("/{id}")
    public Result<Void> deleteSession(@PathVariable("id") Long sessionId) {
        Long userId = UserContext.getUserId();
        chatSessionService.deleteSession(userId, sessionId);
        return Result.ok();
    }

    @GetMapping("/{id}/messages")
    public Result<List<ChatMessage>> listMessages(@PathVariable("id") Long sessionId) {
        Long userId = UserContext.getUserId();
        return Result.ok(chatSessionService.listSessionMessages(userId, sessionId));
    }
}
