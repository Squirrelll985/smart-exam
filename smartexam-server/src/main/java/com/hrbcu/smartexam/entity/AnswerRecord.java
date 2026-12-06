package com.hrbcu.smartexam.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 作答明细实体，对应表 answer_record。
 */
@Data
@TableName("answer_record")
public class AnswerRecord {

    @TableId(type = IdType.AUTO)
    /** 主键 */
    private Long id;

    /** 考试记录 */
    private Long recordId;

    /** 考试 */
    private Long examId;

    /** 题目 */
    private Long questionId;

    /** 作答内容 */
    private String content;

    /** 得分 */
    private BigDecimal score;

    /** 是否自动判分 */
    private Integer autoScored;

    /** 阅卷人 */
    private Long gradedBy;

    /** 阅卷时间 */
    private LocalDateTime gradedAt;

    /** 评语 */
    private String comment;

    /** AI置信度 */
    private BigDecimal aiConfidence;
}
