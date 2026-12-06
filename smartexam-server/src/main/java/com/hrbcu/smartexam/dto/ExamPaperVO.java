package com.hrbcu.smartexam.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 作答用试卷视图，只暴露作答必需字段，不含 answer、analysis。
 */
@Data
public class ExamPaperVO {

    private Long id;

    private String title;

    private BigDecimal totalScore;

    private List<QuestionItem> questions;

    /** 试卷中的一道题，id 为题目主键 */
    @Data
    public static class QuestionItem {

        private Long id;

        private String type;

        private String typeName;

        private String stem;

        /** 选项 [{key,text}] */
        private List<Map<String, String>> options;

        /** 本卷中该题分值 */
        private BigDecimal score;

        private Integer sort;
    }

    /** 保存答案的入参项 */
    @Data
    public static class AnswerItem {

        private Long questionId;

        private String content;
    }
}
