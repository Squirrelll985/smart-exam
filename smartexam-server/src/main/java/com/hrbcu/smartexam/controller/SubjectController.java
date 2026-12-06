package com.hrbcu.smartexam.controller;

import com.hrbcu.smartexam.common.OpLog;
import com.hrbcu.smartexam.common.Result;
import com.hrbcu.smartexam.dto.KnowledgePointVO;
import com.hrbcu.smartexam.entity.KnowledgePoint;
import com.hrbcu.smartexam.entity.Subject;
import com.hrbcu.smartexam.service.SubjectService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 科目与知识点接口。查询对所有登录用户开放，维护仅限管理员。
 */
@RestController
@RequestMapping("/api/subjects")
@RequiredArgsConstructor
public class SubjectController {

    private final SubjectService subjectService;

    @GetMapping
    public Result<List<Map<String, Object>>> list() {
        return Result.ok(subjectService.list());
    }

    @GetMapping("/{id}/knowledge-points")
    public Result<List<KnowledgePointVO>> knowledgePoints(@PathVariable Long id) {
        return Result.ok(subjectService.knowledgePoints(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @OpLog("新增科目")
    public Result<Subject> saveSubject(@RequestBody Subject form) {
        return Result.ok(subjectService.saveSubject(form));
    }

    @PostMapping("/knowledge-points")
    @PreAuthorize("hasRole('ADMIN')")
    @OpLog("维护知识点")
    public Result<KnowledgePoint> saveKnowledgePoint(@RequestBody KnowledgePoint form) {
        return Result.ok(subjectService.saveKnowledgePoint(form));
    }

    @PostMapping("/{id}/knowledge-points")
    @PreAuthorize("hasRole('ADMIN')")
    @OpLog("新增知识点")
    public Result<KnowledgePoint> addKnowledgePoint(@PathVariable Long id,
                                                    @RequestBody KnowledgePoint form) {
        form.setId(null);
        form.setSubjectId(id);
        return Result.ok(subjectService.saveKnowledgePoint(form));
    }

    @PutMapping("/knowledge-points/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @OpLog("修改知识点")
    public Result<KnowledgePoint> updateKnowledgePoint(@PathVariable Long id,
                                                       @RequestBody KnowledgePoint form) {
        form.setId(id);
        return Result.ok(subjectService.saveKnowledgePoint(form));
    }

    @DeleteMapping("/knowledge-points/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @OpLog("删除知识点")
    public Result<Void> deleteKnowledgePoint(@PathVariable Long id) {
        subjectService.deleteKnowledgePoint(id);
        return Result.ok();
    }

    @DeleteMapping("/{id}/knowledge-points/{kpId}")
    @PreAuthorize("hasRole('ADMIN')")
    @OpLog("删除知识点")
    public Result<Void> deleteKnowledgePointOfSubject(@PathVariable Long id, @PathVariable Long kpId) {
        subjectService.deleteKnowledgePoint(kpId);
        return Result.ok();
    }
}
