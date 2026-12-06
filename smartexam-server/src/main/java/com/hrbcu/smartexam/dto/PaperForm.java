package com.hrbcu.smartexam.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 手动组卷入参。
 */
@Data
public class PaperForm {

    private String title;
    private Long subjectId;
    private Integer duration;
    private BigDecimal totalScore;
    private List<Item> questions;

    @Data
    public static class Item {

        private Long questionId;

        /** 本题卷面分值，缺省时取题目建议分值。 */
        private BigDecimal score;
    }
}
