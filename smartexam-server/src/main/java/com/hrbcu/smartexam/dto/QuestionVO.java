package com.hrbcu.smartexam.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 题库展示对象。选项在库里是 JSON 文本，出参时还原成 {key,text} 数组，避免前端二次解析。
 */
@Data
public class QuestionVO {

    private Long id;
    private Long subjectId;
    private String subjectName;
    private Long kpId;
    private String kpName;
    private String type;
    private String typeName;
    private String stem;
    private List<Map<String, String>> options;
    private String answer;
    private String analysis;
    private Integer difficulty;
    private BigDecimal score;
    private String source;
    private Integer usedCount;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
}
