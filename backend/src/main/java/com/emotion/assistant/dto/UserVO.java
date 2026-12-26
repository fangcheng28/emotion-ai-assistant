package com.emotion.assistant.dto;

import com.emotion.assistant.entity.User;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UserVO {

    private Long id;
    private String username;
    private String nickname;
    private String avatar;
    private String signature;
    private Boolean showSignature;
    private LocalDateTime createdAt;

    public static UserVO from(User user) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setAvatar(user.getAvatar());
        vo.setSignature(user.getSignature());
        vo.setShowSignature(Boolean.TRUE.equals(user.getShowSignature()));
        vo.setCreatedAt(user.getCreatedAt());
        return vo;
    }
}
