package com.emotion.assistant.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.emotion.assistant.entity.ChatSession;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ChatSessionMapper extends BaseMapper<ChatSession> {
}
