package com.hrbcu.smartexam.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 学生成绩报告，字段与接口约定第 8 节一致。
 */
@Data
public class RecordReportVO {

    private RecordInfo record;

    private ExamInfo exam;

    private PaperInfo paper;

    private List<AnswerItem> answers;

    private Summary summary;

    @Data
    public static class RecordInfo {

        private Long recordId;

        private Long examId;

        private Long studentId;

        private Integer status;

        private String statusName;

        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime startTime;

        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime submitTime;

        private Integer durationSec;

        private Integer switchCount;

        private BigDecimal objectiveScore;

        private BigDecimal subjectiveScore;

        private BigDecimal totalScore;
    }

    @Data
    public static class ExamInfo {

        private Long id;

        private String title;

        private Long paperId;

        private String paperTitle;

        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime startTime;

        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime endTime;

        private Integer duration;

        private Integer status;

        private String statusName;
    }

    @Data
    public static class PaperInfo {

        private Long id;

        private String title;

        private BigDecimal totalScore;

        private Integer duration;

        private Integer questionCount;
    }

    @Data
    public static class AnswerItem {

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
    }

    @Data
    public static class Summary {

        private BigDecimal score;

        private BigDecimal fullScore;

        private BigDecimal classAvg;

        private BigDecimal classMax;

        private Integer rank;

        private Integer total;

        /** 得分率（百分数） */
        private BigDecimal correctRate;

        private List<KpMastery> kpMastery;

        private String advice;
    }

    @Data
    public static class KpMastery {

        private String kpName;

        private BigDecimal score;

        private BigDecimal fullScore;

        /** 掌握度（百分数） */
        private BigDecimal rate;
    }
}
