package com.hrbcu.smartexam.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 交卷结果。
 */
@Data
public class SubmitResultVO {

    private BigDecimal totalScore;

    private BigDecimal objectiveScore;

    private BigDecimal subjectiveScore;

    /** 待阅主观题数量 */
    private Integer pendingReview;
}
