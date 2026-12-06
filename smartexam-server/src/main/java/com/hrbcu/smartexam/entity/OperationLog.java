package com.hrbcu.smartexam.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作日志实体，对应表 operation_log。
 */
@Data
@TableName("operation_log")
public class OperationLog {

    @TableId(type = IdType.AUTO)
    /** 主键 */
    private Long id;

    /** 用户 */
    private Long userId;

    /** 账号 */
    private String username;

    /** 动作 */
    private String action;

    /** 详情 */
    private String detail;

    /** IP */
    private String ip;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
