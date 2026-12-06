package com.hrbcu.smartexam.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 待阅卷列表项。
 */
@Data
public class PendingVO {

    private Long recordId;

    private String studentName;

    /** 学号，即登录账号 */
    private String studentNo;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime submitTime;

    private BigDecimal objectiveScore;

    private BigDecimal subjectiveScore;

    private BigDecimal totalScore;

    /** 该记录下未评分的主观题数量 */
    private Integer pendingCount;
}
