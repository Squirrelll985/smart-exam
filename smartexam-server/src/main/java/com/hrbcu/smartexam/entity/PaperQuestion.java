package com.hrbcu.smartexam.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 试卷题目实体，对应表 paper_question。
 */
@Data
@TableName("paper_question")
public class PaperQuestion {

    @TableId(type = IdType.AUTO)
    /** 主键 */
    private Long id;

    /** 试卷 */
    private Long paperId;

    /** 题目 */
    private Long questionId;

    /** 分值 */
    private BigDecimal score;

    /** 顺序 */
    private Integer sort;
}
