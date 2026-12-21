package com.emotion.assistant.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.emotion.assistant.entity.ChatMessage;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ChatMessageMapper extends BaseMapper<ChatMessage> {
}
