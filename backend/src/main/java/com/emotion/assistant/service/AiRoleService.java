package com.emotion.assistant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.emotion.assistant.common.BusinessException;
import com.emotion.assistant.dto.CreateRoleRequest;
import com.emotion.assistant.entity.AiRole;
import com.emotion.assistant.entity.ChatSession;
import com.emotion.assistant.mapper.AiRoleMapper;
import com.emotion.assistant.mapper.ChatSessionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class AiRoleService {

    private final AiRoleMapper aiRoleMapper;
    private final ChatSessionMapper chatSessionMapper;

    public List<AiRole> listAvailableRoles(Long userId) {
        return aiRoleMapper.selectList(new LambdaQueryWrapper<AiRole>()
                .and(w -> w.isNull(AiRole::getUserId).or().eq(AiRole::getUserId, userId))
                .orderByDesc(AiRole::getIsDefault)
                .orderByAsc(AiRole::getId));
    }

    public AiRole createRole(Long userId, CreateRoleRequest request) {
        AiRole role = new AiRole();
        role.setUserId(userId);
        role.setName(request.getName().trim());
        role.setTone(request.getTone().trim());
        role.setDescription(request.getDescription() != null ? request.getDescription().trim() : "");
        role.setSystemPrompt(request.getSystemPrompt().trim());
        role.setIsDefault(0);
        role.setCreatedAt(LocalDateTime.now());
        aiRoleMapper.insert(role);
        return role;
    }

    public void deleteRole(Long userId, Long roleId) {
        AiRole role = aiRoleMapper.selectById(roleId);
        if (role == null) {
            throw new BusinessException(404, "角色不存在");
        }
        if (role.getUserId() == null) {
            throw new BusinessException(403, "系统预设角色不可删除");
        }
        if (!Objects.equals(role.getUserId(), userId)) {
            throw new BusinessException(403, "无权删除他人创建的角色");
        }
        Long usedCount = chatSessionMapper.selectCount(new LambdaQueryWrapper<ChatSession>()
                .eq(ChatSession::getRoleId, roleId));
        if (usedCount != null && usedCount > 0) {
            throw new BusinessException(400, "该角色正被会话使用，请先切换会话角色再删除");
        }
        aiRoleMapper.deleteById(roleId);
    }

    public AiRole getAccessibleRoleOrThrow(Long userId, Long roleId) {
        AiRole role = aiRoleMapper.selectById(roleId);
        if (role == null) {
            throw new BusinessException(404, "指定的 AI 角色不存在");
        }
        if (role.getUserId() != null && !Objects.equals(role.getUserId(), userId)) {
            throw new BusinessException(403, "无权使用该 AI 角色");
        }
        return role;
    }

    public AiRole getDefaultRole() {
        AiRole defaultRole = aiRoleMapper.selectOne(new LambdaQueryWrapper<AiRole>()
                .isNull(AiRole::getUserId)
                .eq(AiRole::getIsDefault, 1)
                .last("LIMIT 1"));
        if (defaultRole != null) {
            return defaultRole;
        }
        AiRole fallback = aiRoleMapper.selectOne(new LambdaQueryWrapper<AiRole>()
                .isNull(AiRole::getUserId)
                .orderByAsc(AiRole::getId)
                .last("LIMIT 1"));
        if (fallback == null) {
            throw new BusinessException(500, "系统尚未初始化默认 AI 角色，请先执行 init.sql");
        }
        return fallback;
    }
}
