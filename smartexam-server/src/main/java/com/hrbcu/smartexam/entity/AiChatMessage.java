package com.hrbcu.smartexam.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 智能助手消息实体，对应表 ai_chat_message。
 */
@Data
@TableName("ai_chat_message")
public class AiChatMessage {

    @TableId(type = IdType.AUTO)
    /** 主键 */
    private Long id;

    /** 会话标识 */
    private String sessionId;

    /** 用户 */
    private Long userId;

    /** 角色 */
    private String role;

    /** 内容 */
    private String content;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
