package com.hrbcu.smartexam.dto;

import lombok.Data;

/**
 * 相似题检索结果，score 为 0~1 的相似度。
 */
@Data
public class SimilarQuestionVO {

    private Long id;
    private String stem;
    private Double score;
}
