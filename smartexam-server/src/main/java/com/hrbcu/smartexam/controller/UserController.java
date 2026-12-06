package com.hrbcu.smartexam.controller;

import com.hrbcu.smartexam.common.OpLog;
import com.hrbcu.smartexam.common.Result;
import com.hrbcu.smartexam.common.PageResult;
import com.hrbcu.smartexam.dto.UserForm;
import com.hrbcu.smartexam.dto.UserVO;
import com.hrbcu.smartexam.security.SecurityUtils;
import com.hrbcu.smartexam.service.UserService;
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
 * 用户管理接口，仅管理员可操作。
 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class UserController {

    private final UserService userService;

    @GetMapping
    public Result<PageResult<UserVO>> page(@RequestParam(required = false) String role,
                                           @RequestParam(required = false) String keyword,
                                           @RequestParam(defaultValue = "1") long page,
                                           @RequestParam(defaultValue = "10") long size) {
        return Result.ok(userService.page(role, keyword, page, size));
    }

    @GetMapping("/options")
    public Result<List<UserVO>> options(@RequestParam(required = false) String role) {
        return Result.ok(userService.options(role));
    }

    @PostMapping
    @OpLog("新增用户")
    public Result<UserVO> create(@Valid @RequestBody UserForm form) {
        return Result.ok(userService.create(form));
    }

    @PutMapping("/{id}")
    @OpLog("修改用户")
    public Result<Void> update(@PathVariable Long id, @RequestBody UserForm form) {
        userService.update(id, form);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    @OpLog("删除用户")
    public Result<Void> delete(@PathVariable Long id) {
        userService.delete(id, SecurityUtils.currentId());
        return Result.ok();
    }

    @PostMapping("/{id}/reset-password")
    @OpLog("重置密码")
    public Result<Map<String, String>> resetPassword(@PathVariable Long id) {
        return Result.ok(Map.of("password", userService.resetPassword(id)));
    }
}
