package com.hrbcu.smartexam.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 试卷展示对象。列表接口不返回 questions，详情接口才填充。
 */
@Data
public class PaperVO {

    private Long id;
    private String title;
    private Long subjectId;
    private String subjectName;
    private BigDecimal totalScore;
    private Integer duration;
    private Integer questionCount;
    private String creatorName;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private List<PaperQuestionVO> questions;

    /** 自动组卷题量不足时的提示，非空才返回。 */
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private List<String> warnings;
}
