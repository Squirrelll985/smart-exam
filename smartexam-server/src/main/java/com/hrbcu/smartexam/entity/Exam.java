package com.hrbcu.smartexam.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 考试实体，对应表 exam。
 */
@Data
@TableName("exam")
public class Exam {

    @TableId(type = IdType.AUTO)
    /** 主键 */
    private Long id;

    /** 试卷 */
    private Long paperId;

    /** 考试名称 */
    private String title;

    /** 班级 */
    private Long classId;

    /** 开始时间 */
    private LocalDateTime startTime;

    /** 结束时间 */
    private LocalDateTime endTime;

    /** 时长分钟 */
    private Integer duration;

    /** 状态 */
    private Integer status;

    /** 防作弊配置JSON */
    private String antiCheat;

    /** 创建人 */
    private Long creatorId;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
