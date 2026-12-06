package com.hrbcu.smartexam.controller;

import com.hrbcu.smartexam.common.OpLog;
import com.hrbcu.smartexam.common.Result;
import com.hrbcu.smartexam.dto.ClassVO;
import com.hrbcu.smartexam.dto.UserVO;
import com.hrbcu.smartexam.entity.SysClass;
import com.hrbcu.smartexam.service.ClassService;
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
 * 班级管理接口。
 */
@RestController
@RequestMapping("/api/classes")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
public class ClassController {

    private final ClassService classService;

    @GetMapping
    public Result<List<ClassVO>> list() {
        return Result.ok(classService.list());
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @OpLog("新增班级")
    public Result<Void> create(@RequestBody SysClass form) {
        form.setId(null);
        classService.save(form);
        return Result.ok();
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @OpLog("修改班级")
    public Result<Void> update(@PathVariable Long id, @RequestBody SysClass form) {
        form.setId(id);
        classService.save(form);
        return Result.ok();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    @OpLog("删除班级")
    public Result<Void> delete(@PathVariable Long id) {
        classService.delete(id);
        return Result.ok();
    }

    @GetMapping("/{id}/students")
    public Result<List<UserVO>> students(@PathVariable Long id) {
        return Result.ok(classService.students(id));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{id}/students")
    @OpLog("班级添加学生")
    public Result<Map<String, Integer>> addStudents(@PathVariable Long id,
                                                    @RequestBody Map<String, List<Long>> body) {
        int added = classService.addStudents(id, body.get("studentIds"));
        return Result.ok(Map.of("added", added));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}/students/{studentId}")
    @OpLog("班级移除学生")
    public Result<Void> removeStudent(@PathVariable Long id, @PathVariable Long studentId) {
        classService.removeStudent(id, studentId);
        return Result.ok();
    }
}
