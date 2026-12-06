package com.hrbcu.smartexam.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 知识点实体，对应表 knowledge_point。
 */
@Data
@TableName("knowledge_point")
public class KnowledgePoint {

    @TableId(type = IdType.AUTO)
    /** 主键 */
    private Long id;

    /** 科目 */
    private Long subjectId;

    /** 知识点名称 */
    private String name;

    /** 上级知识点 */
    private Long parentId;

    /** 组卷权重 */
    private BigDecimal weight;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
