package com.hrbcu.smartexam.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 试卷实体，对应表 paper。
 */
@Data
@TableName("paper")
public class Paper {

    @TableId(type = IdType.AUTO)
    /** 主键 */
    private Long id;

    /** 试卷标题 */
    private String title;

    /** 科目 */
    private Long subjectId;

    /** 总分 */
    private BigDecimal totalScore;

    /** 时长分钟 */
    private Integer duration;

    /** 题目数 */
    private Integer questionCount;

    /** 组卷策略JSON */
    private String strategy;

    /** 创建人 */
    private Long creatorId;

    /** 状态 */
    private Integer status;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
