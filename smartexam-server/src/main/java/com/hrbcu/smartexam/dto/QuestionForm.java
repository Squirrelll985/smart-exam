package com.hrbcu.smartexam.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 题目新增/修改入参，同时被 AI 草稿入库复用。
 */
@Data
public class QuestionForm {

    private Long subjectId;

    private Long kpId;

    /** AI 草稿只带知识点名称时，用它在当前科目内反查 kpId。 */
    private String kpName;

    private String type;

    private String stem;

    /**
     * 前端表单传数组，AI 草稿里是已序列化的 JSON 文本，两种形态都要能接住，
     * 因此这里保留 Object，由 Service 统一归一化成库里的字符串。
     */
    private Object options;

    private String answer;

    private String analysis;

    private Integer difficulty;

    private BigDecimal score;
}
