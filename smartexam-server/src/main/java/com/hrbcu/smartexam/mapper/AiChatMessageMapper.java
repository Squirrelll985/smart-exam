package com.hrbcu.smartexam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hrbcu.smartexam.entity.AiChatMessage;
import org.apache.ibatis.annotations.Mapper;

/** 智能助手消息数据访问接口。 */
@Mapper
public interface AiChatMessageMapper extends BaseMapper<AiChatMessage> {
}
