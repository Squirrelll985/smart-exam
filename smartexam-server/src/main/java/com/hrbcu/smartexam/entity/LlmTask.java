package com.hrbcu.smartexam.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 大模型调用记录实体，对应表 llm_task。
 */
@Data
@TableName("llm_task")
public class LlmTask {

    @TableId(type = IdType.AUTO)
    /** 主键 */
    private Long id;

    /** 任务类型 */
    private String taskType;

    /** 触发用户 */
    private Long userId;

    /** 关联类型 */
    private String refType;

    /** 关联ID */
    private Long refId;

    /** 提示词 */
    private String prompt;

    /** 返回内容 */
    private String response;

    /** 模型 */
    private String model;

    /** 状态 */
    private Integer status;

    /** 耗时毫秒 */
    private Integer latencyMs;

    /** 是否本地兜底 */
    private Integer fallback;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
