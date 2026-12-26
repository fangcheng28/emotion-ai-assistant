package com.emotion.assistant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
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
        role.setAvatar(normalizeAvatar(request.getAvatar()));
        role.setTone(request.getTone().trim());
        role.setDescription(request.getDescription() != null ? request.getDescription().trim() : "");
        role.setSystemPrompt(request.getSystemPrompt().trim());
        role.setIsDefault(0);
        role.setCreatedAt(LocalDateTime.now());
        aiRoleMapper.insert(role);
        return role;
    }

    public AiRole updateRole(Long userId, Long roleId, CreateRoleRequest request) {
        AiRole existing = aiRoleMapper.selectById(roleId);
        if (existing == null) {
            throw new BusinessException(404, "角色不存在");
        }
        if (existing.getUserId() == null) {
            throw new BusinessException(403, "系统预设角色不可修改");
        }
        if (!Objects.equals(existing.getUserId(), userId)) {
            throw new BusinessException(403, "无权修改他人创建的角色");
        }

        String name = request.getName().trim();
        String avatar = normalizeAvatar(request.getAvatar());
        String tone = request.getTone().trim();
        String description = request.getDescription() != null ? request.getDescription().trim() : "";
        String systemPrompt = request.getSystemPrompt().trim();

        aiRoleMapper.update(null, new LambdaUpdateWrapper<AiRole>()
                .eq(AiRole::getId, roleId)
                .set(AiRole::getName, name)
                .set(AiRole::getAvatar, avatar)
                .set(AiRole::getTone, tone)
                .set(AiRole::getDescription, description)
                .set(AiRole::getSystemPrompt, systemPrompt));

        existing.setName(name);
        existing.setAvatar(avatar);
        existing.setTone(tone);
        existing.setDescription(description);
        existing.setSystemPrompt(systemPrompt);
        return existing;
    }

    private String normalizeAvatar(String avatar) {
        if (avatar == null) {
            return null;
        }
        String trimmed = avatar.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > 1_500_000) {
            throw new BusinessException(400, "头像图片过大，请重新选择图片");
        }
        return trimmed;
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
