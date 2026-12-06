package com.hrbcu.smartexam.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 试卷中的一道题。score 是题目建议分值，scoreAssigned 是本题在卷面上的实际分值。
 */
@Data
public class PaperQuestionVO {

    /** paper_question 主键。 */
    private Long id;

    /** 题目主键。 */
    private Long questionId;

    private String type;
    private String typeName;
    private String stem;
    private List<Map<String, String>> options;
    private String answer;
    private String analysis;
    private Integer difficulty;
    private BigDecimal score;
    private BigDecimal scoreAssigned;
    private Integer sort;
}
