package com.hrbcu.smartexam.controller;

import com.hrbcu.smartexam.common.OpLog;
import com.hrbcu.smartexam.common.Result;
import com.hrbcu.smartexam.dto.LoginRequest;
import com.hrbcu.smartexam.dto.LoginResponse;
import com.hrbcu.smartexam.dto.UserVO;
import com.hrbcu.smartexam.security.SecurityUtils;
import com.hrbcu.smartexam.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 认证接口。
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.ok(authService.login(request));
    }

    @GetMapping("/me")
    public Result<UserVO> me() {
        return Result.ok(authService.me(SecurityUtils.currentId()));
    }

    @PostMapping("/change-password")
    @OpLog("修改密码")
    public Result<Void> changePassword(@RequestBody Map<String, String> body) {
        authService.changePassword(SecurityUtils.currentId(),
                body.get("oldPassword"), body.get("newPassword"));
        return Result.ok();
    }
}
