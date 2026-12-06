package com.hrbcu.smartexam.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 阅卷详情：一条考试记录的全部作答。
 */
@Data
public class GradingRecordVO {

    private RecordInfo record;

    private ExamInfo exam;

    private Student student;

    private List<GradingAnswerVO> answers;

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

        private Integer duration;

        private Integer status;

        private String statusName;

        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime startTime;

        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime endTime;
    }

    @Data
    public static class Student {

        private String realName;

        /** 学号，即登录账号 */
        private String username;
    }
}
