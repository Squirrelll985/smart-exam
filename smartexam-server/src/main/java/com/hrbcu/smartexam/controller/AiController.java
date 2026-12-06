package com.hrbcu.smartexam.controller;

import com.hrbcu.smartexam.common.Result;
import com.hrbcu.smartexam.security.SecurityUtils;
import com.hrbcu.smartexam.service.AiChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 智能助手接口，三种角色均可使用。
 */
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiChatService aiChatService;

    @GetMapping("/status")
    public Result<Map<String, Object>> status() {
        return Result.ok(aiChatService.status());
    }

    @PostMapping("/chat")
    public Result<Map<String, Object>> chat(@RequestBody Map<String, String> body) {
        return Result.ok(aiChatService.chat(SecurityUtils.currentId(),
                body.get("sessionId"), body.getOrDefault("message", "")));
    }

    @GetMapping("/history")
    public Result<List<Map<String, Object>>> history(@RequestParam String sessionId) {
        return Result.ok(aiChatService.history(sessionId));
    }
}
