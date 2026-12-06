package com.hrbcu.smartexam.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 题目实体，对应表 question。
 */
@Data
@TableName("question")
public class Question {

    @TableId(type = IdType.AUTO)
    /** 主键 */
    private Long id;

    /** 科目 */
    private Long subjectId;

    /** 知识点 */
    private Long kpId;

    /** 题型 */
    private String type;

    /** 题干 */
    private String stem;

    /** 选项JSON */
    private String options;

    /** 标准答案 */
    private String answer;

    /** 解析 */
    private String analysis;

    /** 难度 */
    private Integer difficulty;

    /** 建议分值 */
    private BigDecimal score;

    /** 来源 */
    private String source;

    /** 状态 */
    private Integer status;

    /** 创建人 */
    private Long creatorId;

    /** 使用次数 */
    private Integer usedCount;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;
}
