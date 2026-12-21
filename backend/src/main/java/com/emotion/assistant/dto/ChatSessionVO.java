package com.emotion.assistant.dto;

import com.emotion.assistant.entity.AiRole;
import com.emotion.assistant.entity.ChatSession;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ChatSessionVO {

    private Long id;
    private Long roleId;
    private String roleName;
    private String roleTone;
    private String title;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static ChatSessionVO of(ChatSession session, AiRole role) {
        ChatSessionVO vo = new ChatSessionVO();
        vo.setId(session.getId());
        vo.setRoleId(session.getRoleId());
        if (role != null) {
            vo.setRoleName(role.getName());
            vo.setRoleTone(role.getTone());
        }
        vo.setTitle(session.getTitle());
        vo.setCreatedAt(session.getCreatedAt());
        vo.setUpdatedAt(session.getUpdatedAt());
        return vo;
    }
}
