package com.emotion.assistant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.emotion.assistant.common.BusinessException;
import com.emotion.assistant.dto.ChatSessionVO;
import com.emotion.assistant.dto.CreateSessionRequest;
import com.emotion.assistant.entity.AiRole;
import com.emotion.assistant.entity.ChatMessage;
import com.emotion.assistant.entity.ChatSession;
import com.emotion.assistant.mapper.AiRoleMapper;
import com.emotion.assistant.mapper.ChatMessageMapper;
import com.emotion.assistant.mapper.ChatSessionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ChatSessionService {

    private final ChatSessionMapper chatSessionMapper;
    private final ChatMessageMapper chatMessageMapper;
    private final AiRoleMapper aiRoleMapper;
    private final AiRoleService aiRoleService;

    public List<ChatSessionVO> listSessions(Long userId) {
        List<ChatSession> sessions = chatSessionMapper.selectList(new LambdaQueryWrapper<ChatSession>()
                .eq(ChatSession::getUserId, userId)
                .orderByDesc(ChatSession::getUpdatedAt)
                .orderByDesc(ChatSession::getId));
        if (sessions.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Long> roleIds = sessions.stream()
                .map(ChatSession::getRoleId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, AiRole> roleMap = roleIds.isEmpty()
                ? Collections.emptyMap()
                : aiRoleMapper.selectBatchIds(roleIds).stream()
                .collect(Collectors.toMap(AiRole::getId, Function.identity()));

        return sessions.stream()
                .map(s -> ChatSessionVO.of(s, roleMap.get(s.getRoleId())))
                .toList();
    }

    public ChatSessionVO createSession(Long userId, CreateSessionRequest request) {
        AiRole role = (request != null && request.getRoleId() != null)
                ? aiRoleService.getAccessibleRoleOrThrow(userId, request.getRoleId())
                : aiRoleService.getDefaultRole();

        String title = (request != null && request.getTitle() != null && !request.getTitle().isBlank())
                ? request.getTitle().trim()
                : "新对话";

        LocalDateTime now = LocalDateTime.now();
        ChatSession session = new ChatSession();
        session.setUserId(userId);
        session.setRoleId(role.getId());
        session.setTitle(title);
        session.setDeleted(0);
        session.setCreatedAt(now);
        session.setUpdatedAt(now);
        chatSessionMapper.insert(session);

        return ChatSessionVO.of(session, role);
    }

    public ChatSessionVO updateSessionRole(Long userId, Long sessionId, Long roleId) {
        ChatSession session = getOwnedSessionOrThrow(userId, sessionId);
        AiRole role = aiRoleService.getAccessibleRoleOrThrow(userId, roleId);

        session.setRoleId(role.getId());
        session.setUpdatedAt(LocalDateTime.now());
        chatSessionMapper.updateById(session);

        return ChatSessionVO.of(session, role);
    }

    public void deleteSession(Long userId, Long sessionId) {
        ChatSession session = getOwnedSessionOrThrow(userId, sessionId);
        chatSessionMapper.deleteById(session.getId());
    }

    public List<ChatMessage> listSessionMessages(Long userId, Long sessionId) {
        getOwnedSessionOrThrow(userId, sessionId);
        return chatMessageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getSessionId, sessionId)
                .orderByAsc(ChatMessage::getCreatedAt)
                .orderByAsc(ChatMessage::getId));
    }

    public ChatSession getOwnedSessionOrThrow(Long userId, Long sessionId) {
        ChatSession session = chatSessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BusinessException(404, "会话不存在");
        }
        if (!Objects.equals(session.getUserId(), userId)) {
            throw new BusinessException(403, "无权访问该会话");
        }
        return session;
    }
}
