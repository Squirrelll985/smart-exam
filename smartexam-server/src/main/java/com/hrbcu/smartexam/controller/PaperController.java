package com.hrbcu.smartexam.controller;

import com.hrbcu.smartexam.common.OpLog;
import com.hrbcu.smartexam.common.PageResult;
import com.hrbcu.smartexam.common.Result;
import com.hrbcu.smartexam.dto.AutoPaperRequest;
import com.hrbcu.smartexam.dto.PaperForm;
import com.hrbcu.smartexam.dto.PaperVO;
import com.hrbcu.smartexam.service.PaperService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 试卷接口。组卷与删除均限定教师、管理员。
 */
@RestController
@RequestMapping("/api/papers")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
public class PaperController {

    private final PaperService paperService;

    @GetMapping
    public Result<PageResult<PaperVO>> page(
            @RequestParam(value = "subjectId", required = false) Long subjectId,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "page", defaultValue = "1") long page,
            @RequestParam(value = "size", defaultValue = "10") long size) {
        return Result.ok(paperService.page(subjectId, keyword, page, size));
    }

    @GetMapping("/{id}")
    public Result<PaperVO> detail(@PathVariable("id") Long id) {
        return Result.ok(paperService.detail(id));
    }

    @PostMapping
    @OpLog("新增试卷")
    public Result<PaperVO> create(@RequestBody PaperForm form) {
        return Result.ok(paperService.create(form));
    }

    @PostMapping("/auto")
    @OpLog("自动组卷")
    public Result<PaperVO> auto(@RequestBody AutoPaperRequest request) {
        return Result.ok(paperService.auto(request));
    }

    @DeleteMapping("/{id}")
    @OpLog("删除试卷")
    public Result<Void> delete(@PathVariable("id") Long id) {
        paperService.delete(id);
        return Result.ok();
    }
}
