package com.hrbcu.smartexam.log;

import com.hrbcu.smartexam.entity.OperationLog;
import com.hrbcu.smartexam.mapper.OperationLogMapper;
import com.hrbcu.smartexam.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;

/**
 * 操作日志写入。异步执行，避免影响接口响应时间。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LogService {

    private final OperationLogMapper operationLogMapper;

    @Async
    public void record(String action, String detail) {
        try {
            OperationLog logRow = new OperationLog();
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof LoginUser user) {
                logRow.setUserId(user.getId());
                logRow.setUsername(user.getUsername());
            }
            logRow.setAction(action);
            logRow.setDetail(detail != null && detail.length() > 480 ? detail.substring(0, 480) : detail);
            logRow.setIp(clientIp());
            logRow.setCreatedAt(LocalDateTime.now());
            operationLogMapper.insert(logRow);
        } catch (Exception e) {
            log.warn("写操作日志失败：{}", e.getMessage());
        }
    }

    private String clientIp() {
        ServletRequestAttributes attrs =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            return "-";
        }
        HttpServletRequest request = attrs.getRequest();
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
