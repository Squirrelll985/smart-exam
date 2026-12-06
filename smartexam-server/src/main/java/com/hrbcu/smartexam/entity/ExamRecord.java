package com.hrbcu.smartexam.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 考试记录实体，对应表 exam_record。
 */
@Data
@TableName("exam_record")
public class ExamRecord {

    @TableId(type = IdType.AUTO)
    /** 主键 */
    private Long id;

    /** 考试 */
    private Long examId;

    /** 学生 */
    private Long studentId;

    /** 班级 */
    private Long classId;

    /** 开始作答 */
    private LocalDateTime startTime;

    /** 交卷时间 */
    private LocalDateTime submitTime;

    /** 状态 */
    private Integer status;

    /** 客观分 */
    private BigDecimal objectiveScore;

    /** 主观分 */
    private BigDecimal subjectiveScore;

    /** 总分 */
    private BigDecimal totalScore;

    /** 切屏次数 */
    private Integer switchCount;

    /** 作答秒数 */
    private Integer durationSec;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
