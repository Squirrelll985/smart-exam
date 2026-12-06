package com.hrbcu.smartexam.controller;

import com.hrbcu.smartexam.common.Result;
import com.hrbcu.smartexam.dto.ExamAnalysisVO;
import com.hrbcu.smartexam.service.AnalysisService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 统计分析接口：单场考试分析、班级统计与趋势。
 */
@RestController
@RequestMapping("/api/analysis")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
public class AnalysisController {

    private final AnalysisService analysisService;

    @GetMapping("/exams/{examId}")
    public Result<ExamAnalysisVO> analyze(@PathVariable Long examId) {
        return Result.ok(analysisService.analyze(examId));
    }

    @GetMapping("/classes")
    public Result<List<AnalysisService.ClassStat>> classStats() {
        return Result.ok(analysisService.classStats());
    }

    @GetMapping("/classes/{classId}/trend")
    public Result<List<AnalysisService.TrendPoint>> trend(@PathVariable Long classId) {
        return Result.ok(analysisService.trend(classId));
    }
}
