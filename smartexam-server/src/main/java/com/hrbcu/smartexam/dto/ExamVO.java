package com.hrbcu.smartexam.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 考试列表与详情视图，字段与接口约定第 7 节一致。
 */
@Data
public class ExamVO {

    private Long id;

    private String title;

    private Long paperId;

    private String paperTitle;

    private Long classId;

    private String className;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    /** 时长（分钟） */
    private Integer duration;

    /** 生效状态：0 草稿、1 已发布、2 进行中、3 已结束 */
    private Integer status;

    private String statusName;

    /** 考试班级学生数 */
    private Integer participants;

    /** 已交卷人数 */
    private Integer submitted;

    private BigDecimal avgScore;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
}
