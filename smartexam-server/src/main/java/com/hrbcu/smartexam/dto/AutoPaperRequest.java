package com.hrbcu.smartexam.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 自动组卷入参：按题型规则在科目（可选知识点范围）内抽题。
 */
@Data
public class AutoPaperRequest {

    private String title;
    private Long subjectId;
    private Integer duration;
    private BigDecimal totalScore;

    /** 为空表示不限知识点。 */
    private List<Long> kpIds;

    private List<Rule> rules;

    @Data
    public static class Rule {

        private String type;
        private Integer count;
        private BigDecimal score;
    }
}
