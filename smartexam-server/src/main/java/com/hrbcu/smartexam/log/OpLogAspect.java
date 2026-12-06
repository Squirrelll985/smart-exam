package com.hrbcu.smartexam.log;

import com.hrbcu.smartexam.common.OpLog;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 拦截标注了 {@link OpLog} 的方法，记录动作与入参。
 */
@Aspect
@Component
@RequiredArgsConstructor
public class OpLogAspect {

    private final LogService logService;

    @Around("@annotation(opLog)")
    public Object around(ProceedingJoinPoint joinPoint, OpLog opLog) throws Throwable {
        Object result = joinPoint.proceed();
        try {
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            String args = Arrays.stream(joinPoint.getArgs())
                    .map(this::brief)
                    .collect(Collectors.joining(", "));
            logService.record(opLog.value(),
                    signature.getDeclaringType().getSimpleName() + "." + signature.getName() + "(" + args + ")");
        } catch (Exception ignored) {
            // 日志失败不影响业务结果
        }
        return result;
    }

    private String brief(Object arg) {
        if (arg == null) {
            return "null";
        }
        if (arg instanceof MultipartFile file) {
            return "file:" + file.getOriginalFilename();
        }
        String text = String.valueOf(arg);
        return text.length() > 120 ? text.substring(0, 120) + "..." : text;
    }
}
