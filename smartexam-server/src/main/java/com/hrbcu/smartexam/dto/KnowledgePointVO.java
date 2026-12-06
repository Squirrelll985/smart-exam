package com.hrbcu.smartexam.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 知识点视图对象。
 */
@Data
public class KnowledgePointVO {

    private Long id;
    private Long subjectId;
    private String name;
    private Long parentId;
    private BigDecimal weight;
    private Integer questionCount;
}
