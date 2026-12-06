package com.hrbcu.smartexam.dto;

import lombok.Data;

import java.util.Map;

/**
 * 开考 / 断点续考返回体，同时也是“读取作答页”的返回体。
 * 结构对应接口约定 {@code POST /api/exams/{id}/start} 与 {@code GET /api/records/{recordId}}。
 */
@Data
public class StartExamVO {

    private Long recordId;

    private Long examId;

    private String title;

    /** 考试时长（分钟） */
    private Integer duration;

    /** 剩余作答秒数 */
    private Integer remainingSeconds;

    /** 试卷（绝不含标准答案、解析） */
    private ExamPaperVO paper;

    /** 已保存答案：questionId 字符串 -> 作答内容 */
    private Map<String, String> savedAnswers;
}
