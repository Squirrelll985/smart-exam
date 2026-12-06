package com.hrbcu.smartexam.controller;

import com.hrbcu.smartexam.common.OpLog;
import com.hrbcu.smartexam.common.PageResult;
import com.hrbcu.smartexam.common.Result;
import com.hrbcu.smartexam.dto.GenerateRequest;
import com.hrbcu.smartexam.dto.ImportResult;
import com.hrbcu.smartexam.dto.QuestionForm;
import com.hrbcu.smartexam.dto.QuestionVO;
import com.hrbcu.smartexam.dto.SimilarQuestionVO;
import com.hrbcu.smartexam.service.QuestionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 题库接口。方法级权限统一限定教师与管理员。
 */
@RestController
@RequestMapping("/api/questions")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
public class QuestionController {

    private final QuestionService questionService;

    @GetMapping
    public Result<PageResult<QuestionVO>> page(
            @RequestParam(value = "subjectId", required = false) Long subjectId,
            @RequestParam(value = "type", required = false) String type,
            @RequestParam(value = "difficulty", required = false) Integer difficulty,
            @RequestParam(value = "kpId", required = false) Long kpId,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "source", required = false) String source,
            @RequestParam(value = "page", defaultValue = "1") long page,
            @RequestParam(value = "size", defaultValue = "10") long size) {
        return Result.ok(questionService.page(subjectId, type, difficulty, kpId, keyword, source, page, size));
    }

    @GetMapping("/{id}")
    public Result<QuestionVO> detail(@PathVariable("id") Long id) {
        return Result.ok(questionService.detail(id));
    }

    @PostMapping
    @OpLog("新增题目")
    public Result<QuestionVO> create(@RequestBody QuestionForm form) {
        return Result.ok(questionService.create(form));
    }

    @PutMapping("/{id}")
    @OpLog("修改题目")
    public Result<QuestionVO> update(@PathVariable("id") Long id, @RequestBody QuestionForm form) {
        return Result.ok(questionService.update(id, form));
    }

    @DeleteMapping("/{id}")
    @OpLog("删除题目")
    public Result<Void> delete(@PathVariable("id") Long id) {
        questionService.delete(id);
        return Result.ok();
    }

    /** 契约请求体为 {ids:[]}，无需额外 DTO，直接按 Map 读取。 */
    @PostMapping("/batch-delete")
    @OpLog("批量删除题目")
    public Result<Void> batchDelete(@RequestBody Map<String, List<Long>> body) {
        questionService.batchDelete(body == null ? null : body.get("ids"));
        return Result.ok();
    }

    @PostMapping("/import")
    @OpLog("导入题目")
    public Result<ImportResult> importExcel(@RequestParam("file") MultipartFile file,
                                            @RequestParam(value = "subjectId", required = false) Long subjectId) {
        return Result.ok(questionService.importExcel(file, subjectId));
    }

    /** 文件流接口不套 Result，直接返回二进制并设置下载头。 */
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam(value = "subjectId", required = false) Long subjectId) {
        byte[] content = questionService.export(subjectId);
        String fileName = "题库导出_"
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmm")) + ".xlsx";
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(fileName, StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(content);
    }

    @PostMapping("/ai-generate")
    @OpLog("AI 命题")
    public Result<Map<String, Object>> aiGenerate(@RequestBody GenerateRequest request) {
        return Result.ok(questionService.aiGenerate(request));
    }

    @PostMapping("/ai-save")
    @OpLog("AI 题目入库")
    public Result<Map<String, Integer>> aiSave(@RequestBody GenerateRequest request) {
        int saved = questionService.aiSave(request);
        return Result.ok(Map.of("saved", saved));
    }

    @PostMapping("/similar")
    public Result<List<SimilarQuestionVO>> similar(@RequestBody QuestionForm form) {
        return Result.ok(questionService.similar(form));
    }
}
