package com.hrbcu.smartexam.controller;

import com.hrbcu.smartexam.common.OpLog;
import com.hrbcu.smartexam.common.PageResult;
import com.hrbcu.smartexam.common.Result;
import com.hrbcu.smartexam.dto.GradingRecordVO;
import com.hrbcu.smartexam.dto.PendingVO;
import com.hrbcu.smartexam.service.GradingService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 阅卷接口：待阅列表、单题给分、AI 建议、完成阅卷与批量 AI 阅卷。
 */
@RestController
@RequestMapping("/api/grading")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
public class GradingController {

    private final GradingService gradingService;

    @GetMapping("/pending")
    public Result<PageResult<PendingVO>> pending(@RequestParam(required = false) Long examId,
                                                 @RequestParam(defaultValue = "1") long page,
                                                 @RequestParam(defaultValue = "10") long size) {
        return Result.ok(gradingService.pending(examId, page, size));
    }

    @GetMapping("/records/{recordId}")
    public Result<GradingRecordVO> detail(@PathVariable Long recordId) {
        return Result.ok(gradingService.detail(recordId));
    }

    @PostMapping("/answers/{answerId}")
    @OpLog("主观题评分")
    public Result<Void> gradeAnswer(@PathVariable Long answerId, @RequestBody GradeRequest request) {
        gradingService.gradeAnswer(answerId, request.getScore(), request.getComment());
        return Result.ok();
    }

    @PostMapping("/ai-suggest/{answerId}")
    @OpLog("AI评分建议")
    public Result<GradingService.AiSuggest> aiSuggest(@PathVariable Long answerId) {
        return Result.ok(gradingService.aiSuggest(answerId));
    }

    @PostMapping("/records/{recordId}/finish")
    @OpLog("完成阅卷")
    public Result<Map<String, Object>> finish(@PathVariable Long recordId) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalScore", gradingService.finish(recordId));
        return Result.ok(result);
    }

    @PostMapping("/exams/{examId}/auto-grade")
    @OpLog("批量AI阅卷")
    public Result<Map<String, Object>> autoGrade(@PathVariable Long examId) {
        return Result.ok(gradingService.autoGradeExam(examId));
    }

    /** 单题给分入参。 */
    @Data
    public static class GradeRequest {

        private BigDecimal score;

        private String comment;
    }
}
