package com.hrbcu.smartexam.controller;

import com.hrbcu.smartexam.common.OpLog;
import com.hrbcu.smartexam.common.PageResult;
import com.hrbcu.smartexam.common.Result;
import com.hrbcu.smartexam.dto.ExamForm;
import com.hrbcu.smartexam.dto.ExamVO;
import com.hrbcu.smartexam.dto.StartExamVO;
import com.hrbcu.smartexam.dto.StudentExamVO;
import com.hrbcu.smartexam.service.ExamService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 考试接口：教师端管理与学生端列表、开考。
 */
@RestController
@RequestMapping("/api/exams")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
public class ExamController {

    private final ExamService examService;

    @GetMapping
    public Result<PageResult<ExamVO>> page(@RequestParam(required = false) Long classId,
                                           @RequestParam(required = false) Integer status,
                                           @RequestParam(required = false) String keyword,
                                           @RequestParam(defaultValue = "1") long page,
                                           @RequestParam(defaultValue = "10") long size) {
        return Result.ok(examService.page(classId, status, keyword, page, size));
    }

    /** 学生端我的考试，需覆盖类上的教师权限声明。 */
    @GetMapping("/student/list")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<List<StudentExamVO>> studentList() {
        return Result.ok(examService.studentList());
    }

    @GetMapping("/{id}")
    public Result<ExamVO> detail(@PathVariable Long id) {
        return Result.ok(examService.detail(id));
    }

    @PostMapping
    @OpLog("新增考试")
    public Result<Void> create(@Valid @RequestBody ExamForm form) {
        examService.create(form);
        return Result.ok();
    }

    @PutMapping("/{id}")
    @OpLog("修改考试")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody ExamForm form) {
        examService.update(id, form);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    @OpLog("删除考试")
    public Result<Void> delete(@PathVariable Long id) {
        examService.delete(id);
        return Result.ok();
    }

    @PostMapping("/{id}/publish")
    @OpLog("发布考试")
    public Result<Void> publish(@PathVariable Long id) {
        examService.publish(id);
        return Result.ok();
    }

    @PostMapping("/{id}/finish")
    @OpLog("结束考试")
    public Result<Map<String, Object>> finish(@PathVariable Long id) {
        return Result.ok(examService.finish(id));
    }

    @GetMapping("/{id}/records")
    public Result<List<ExamService.RecordItem>> records(@PathVariable Long id) {
        return Result.ok(examService.records(id));
    }

    @PostMapping("/{id}/start")
    @PreAuthorize("hasRole('STUDENT')")
    @OpLog("开始考试")
    public Result<StartExamVO> start(@PathVariable Long id) {
        return Result.ok(examService.start(id));
    }
}
