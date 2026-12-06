package com.hrbcu.smartexam.dto;

import lombok.Data;

import java.util.List;

/**
 * AI 命题入参。ai-save 复用同一结构：生成参数被忽略，只读取 subjectId、kpId 与 items。
 */
@Data
public class GenerateRequest {

    private Long subjectId;

    private Long kpId;

    private String type;

    private Integer count;

    private Integer difficulty;

    private Double score;

    /** ai-save 的草稿列表。 */
    private List<QuestionForm> items;
}
