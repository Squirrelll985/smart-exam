package com.hrbcu.smartexam.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 学生端“我的考试”列表项，字段与接口约定第 8 节一致。
 */
@Data
public class StudentExamVO {

    private Long id;

    private String title;

    private String className;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    private Integer duration;

    private Integer status;

    private String statusName;

    /** 尚未生成记录时为空 */
    private Long recordId;

    /** 记录状态：0 作答中、1 待阅卷、2 已阅卷、3 超时未交 */
    private Integer recordStatus;

    private BigDecimal score;

    private BigDecimal fullScore;

    /** 当前是否可以进入作答 */
    private Boolean canStart;
}
