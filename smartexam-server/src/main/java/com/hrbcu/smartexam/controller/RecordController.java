package com.hrbcu.smartexam.controller;

import com.hrbcu.smartexam.common.OpLog;
import com.hrbcu.smartexam.common.PageResult;
import com.hrbcu.smartexam.common.Result;
import com.hrbcu.smartexam.dto.RecordReportVO;
import com.hrbcu.smartexam.dto.SaveAnswerRequest;
import com.hrbcu.smartexam.dto.StartExamVO;
import com.hrbcu.smartexam.dto.SubmitResultVO;
import com.hrbcu.smartexam.service.RecordService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 学生作答接口：作答页、保存答案、切屏上报、交卷、我的成绩与报告。
 */
@RestController
@RequestMapping("/api/records")
@RequiredArgsConstructor
@PreAuthorize("hasRole('STUDENT')")
public class RecordController {

    private final RecordService recordService;

    @GetMapping("/my")
    public Result<PageResult<RecordService.MyScoreItem>> myScores(@RequestParam(defaultValue = "1") long page,
                                                                  @RequestParam(defaultValue = "10") long size) {
        return Result.ok(recordService.myScores(page, size));
    }

    /** 教师也可查看作答页结构，用于核对题目。 */
    @GetMapping("/{recordId}")
    @PreAuthorize("hasAnyRole('STUDENT','TEACHER','ADMIN')")
    public Result<StartExamVO> paper(@PathVariable Long recordId) {
        return Result.ok(recordService.paper(recordId));
    }

    @PutMapping("/{recordId}/save")
    @OpLog("保存答案")
    public Result<Map<String, Object>> save(@PathVariable Long recordId,
                                            @Valid @RequestBody SaveAnswerRequest request) {
        return Result.ok(recordService.save(recordId, request.getAnswers()));
    }

    @PostMapping("/{recordId}/switch")
    @OpLog("切屏上报")
    public Result<Map<String, Object>> switchScreen(@PathVariable Long recordId) {
        return Result.ok(recordService.switchScreen(recordId));
    }

    @PostMapping("/{recordId}/submit")
    @OpLog("交卷")
    public Result<SubmitResultVO> submit(@PathVariable Long recordId) {
        return Result.ok(recordService.submit(recordId));
    }

    @GetMapping("/{recordId}/report")
    public Result<RecordReportVO> report(@PathVariable Long recordId) {
        return Result.ok(recordService.report(recordId));
    }
}
