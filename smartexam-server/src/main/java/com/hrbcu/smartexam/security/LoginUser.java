package com.hrbcu.smartexam.security;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 登录后写入 SecurityContext 的用户信息。
 */
@Data
@AllArgsConstructor
public class LoginUser {

    private Long id;
    private String username;
    private String name;
    private String role;

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }

    public boolean isTeacher() {
        return "TEACHER".equals(role);
    }

    public boolean isStudent() {
        return "STUDENT".equals(role);
    }
}
