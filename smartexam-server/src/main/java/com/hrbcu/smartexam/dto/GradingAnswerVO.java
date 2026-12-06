package com.hrbcu.smartexam.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 阅卷详情中的单题作答。
 */
@Data
public class GradingAnswerVO {

    private Long answerId;

    private Long questionId;

    private String type;

    private String typeName;

    private String stem;

    private List<Map<String, String>> options;

    private String standardAnswer;

    private String analysis;

    private String content;

    private BigDecimal score;

    private BigDecimal fullScore;

    private String comment;

    private BigDecimal aiConfidence;

    /** 是否已给分 */
    private Boolean graded;
}
