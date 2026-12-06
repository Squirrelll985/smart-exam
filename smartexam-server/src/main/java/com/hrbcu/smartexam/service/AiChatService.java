package com.hrbcu.smartexam.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hrbcu.smartexam.entity.AiChatMessage;
import com.hrbcu.smartexam.llm.LlmService;
import com.hrbcu.smartexam.mapper.AiChatMessageMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 课程答疑助手。回答由大模型给出，未配置密钥时由本地规则引擎基于题库解析生成。
 */
@Service
@RequiredArgsConstructor
public class AiChatService {

    private final LlmService llmService;
    private final AiChatMessageMapper messageMapper;

    public Map<String, Object> status() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("available", llmService.available());
        m.put("model", llmService.modelName());
        return m;
    }

    public Map<String, Object> chat(Long userId, String sessionId, String message) {
        String sid = sessionId == null || sessionId.isBlank() ? UUID.randomUUID().toString() : sessionId;
        save(sid, userId, "user", message);
        String reply = llmService.tutor(message, userId);
        save(sid, userId, "assistant", reply);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("sessionId", sid);
        result.put("reply", reply);
        result.put("fallback", !llmService.available());
        result.put("suggestions", List.of(
                "结构化分析与面向对象分析的区别是什么",
                "第三范式怎么判断，能举个例子吗",
                "简答题按什么结构写才能拿到要点分"));
        return result;
    }

    public List<Map<String, Object>> history(String sessionId) {
        return messageMapper.selectList(new LambdaQueryWrapper<AiChatMessage>()
                        .eq(AiChatMessage::getSessionId, sessionId)
                        .orderByAsc(AiChatMessage::getId)).stream()
                .map(m -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("role", m.getRole());
                    row.put("content", m.getContent());
                    row.put("createdAt", m.getCreatedAt());
                    return row;
                }).collect(Collectors.toList());
    }

    private void save(String sessionId, Long userId, String role, String content) {
        AiChatMessage msg = new AiChatMessage();
        msg.setSessionId(sessionId);
        msg.setUserId(userId);
        msg.setRole(role);
        msg.setContent(content);
        msg.setCreatedAt(LocalDateTime.now());
        messageMapper.insert(msg);
    }
}
