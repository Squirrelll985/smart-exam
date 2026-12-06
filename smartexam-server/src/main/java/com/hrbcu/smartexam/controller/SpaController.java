package com.hrbcu.smartexam.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 前端为单页应用，直接访问深层路由时由服务端返回 index.html，
 * 避免刷新页面出现 404。接口路径不使用这些映射。
 */
@Controller
public class SpaController {

    @GetMapping({"/", "/login", "/dashboard", "/questions", "/papers", "/exams", "/grading",
            "/analysis", "/my-exams", "/my-scores", "/ai-assistant", "/users", "/classes",
            "/subjects", "/notices", "/logs", "/exam/{examId}"})
    public String index() {
        return "forward:/index.html";
    }
}
