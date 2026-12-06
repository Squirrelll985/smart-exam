package com.hrbcu.smartexam.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 公告实体，对应表 notice。
 */
@Data
@TableName("notice")
public class Notice {

    @TableId(type = IdType.AUTO)
    /** 主键 */
    private Long id;

    /** 标题 */
    private String title;

    /** 内容 */
    private String content;

    /** 发布人 */
    private Long authorId;

    /** 状态 */
    private Integer status;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
