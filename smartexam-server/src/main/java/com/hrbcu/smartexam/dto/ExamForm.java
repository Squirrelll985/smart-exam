package com.hrbcu.smartexam.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 考试新增、修改请求体。
 */
@Data
public class ExamForm {

    @NotNull(message = "请选择试卷")
    private Long paperId;

    @NotBlank(message = "请填写考试名称")
    private String title;

    @NotNull(message = "请选择考试班级")
    private Long classId;

    @NotNull(message = "请选择开始时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    @NotNull(message = "请选择结束时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    @NotNull(message = "请填写考试时长")
    @Min(value = 1, message = "考试时长至少 1 分钟")
    private Integer duration;

    /** 防作弊配置，原样序列化后存入 exam.anti_cheat */
    private AntiCheat antiCheat;

    @Data
    public static class AntiCheat {

        /** 允许切屏次数 */
        private Integer switchLimit;

        /** 是否禁止复制 */
        private Boolean limitCopy;
    }
}
