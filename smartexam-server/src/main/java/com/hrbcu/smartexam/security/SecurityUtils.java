package com.hrbcu.smartexam.security;

import com.hrbcu.smartexam.common.BizException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 读取当前登录用户的便捷入口。
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static LoginUser current() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof LoginUser)) {
            throw new BizException(401, "登录状态已失效，请重新登录");
        }
        return (LoginUser) auth.getPrincipal();
    }

    public static Long currentId() {
        return current().getId();
    }

    public static boolean isStudent() {
        return current().isStudent();
    }

    public static boolean isAdmin() {
        return current().isAdmin();
    }
}
