package com.hrbcu.smartexam.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hrbcu.smartexam.common.OpLog;
import com.hrbcu.smartexam.common.PageResult;
import com.hrbcu.smartexam.common.Result;
import com.hrbcu.smartexam.entity.OperationLog;
import com.hrbcu.smartexam.mapper.OperationLogMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 操作日志查询接口。
 */
@RestController
@RequestMapping("/api/logs")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class LogController {

    private final OperationLogMapper logMapper;

    @GetMapping
    public Result<PageResult<OperationLog>> page(@RequestParam(required = false) String keyword,
                                                 @RequestParam(defaultValue = "1") long page,
                                                 @RequestParam(defaultValue = "10") long size) {
        Page<OperationLog> result = logMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<OperationLog>()
                        .and(keyword != null && !keyword.isBlank(), w -> w
                                .like(OperationLog::getAction, keyword)
                                .or().like(OperationLog::getUsername, keyword))
                        .orderByDesc(OperationLog::getId));
        return Result.ok(PageResult.of(result));
    }

    @GetMapping("/recent")
    public Result<java.util.List<OperationLog>> recent() {
        return Result.ok(logMapper.selectList(new LambdaQueryWrapper<OperationLog>()
                .orderByDesc(OperationLog::getId).last("limit 5")));
    }

    @OpLog("导出日志")
    @GetMapping("/export")
    public Result<String> export() {
        return Result.ok("日志导出功能由运维侧按月归档，此处仅记录审计动作");
    }
}
