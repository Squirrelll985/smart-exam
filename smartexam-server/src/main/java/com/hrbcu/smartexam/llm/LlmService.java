package com.hrbcu.smartexam.llm;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hrbcu.smartexam.entity.LlmTask;
import com.hrbcu.smartexam.entity.Question;
import com.hrbcu.smartexam.mapper.LlmTaskMapper;
import com.hrbcu.smartexam.mapper.QuestionMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 大模型能力封装。统一处理提示词构造、结果解析、失败降级与调用记录。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LlmService {

    private final LlmClient client;
    private final LlmProperties properties;
    private final LocalAiEngine localEngine;
    private final LlmTaskMapper llmTaskMapper;
    private final QuestionMapper questionMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public boolean available() {
        return client.available();
    }

    public String modelName() {
        return client.available() ? client.modelName() : "local-rule-engine";
    }

    /** 命题结果包装，附带是否降级标记。 */
    public record GenResult(List<GeneratedQuestion> items, boolean fallback) {
    }

    /**
     * 按知识点生成题目草稿。
     */
    public GenResult generateQuestions(Long subjectId, String subjectName, Long kpId, String kpName,
                                       String type, int count, Integer difficulty, double score, Long userId) {
        String typeName = typeName(type);
        String prompt = PromptTemplates.questionUser(subjectName, kpName, typeName, count,
                difficulty == null ? 3 : difficulty, (int) score);
        long start = System.currentTimeMillis();
        if (client.available()) {
            try {
                String raw = client.chat(PromptTemplates.QUESTION_SYSTEM, prompt);
                List<GeneratedQuestion> items = parseQuestions(raw, kpName, type);
                if (!items.isEmpty()) {
                    saveTask("GENERATE_QUESTION", userId, "knowledge_point", kpId, prompt, raw,
                            System.currentTimeMillis() - start, 0);
                    return new GenResult(items, false);
                }
            } catch (Exception e) {
                log.warn("大模型命题失败，转本地规则引擎：{}", e.getMessage());
                saveTask("GENERATE_QUESTION", userId, "knowledge_point", kpId, prompt,
                        e.getMessage(), System.currentTimeMillis() - start, 1);
            }
        }
        List<GeneratedQuestion> items = localEngine.generate(subjectId, kpId, type, count, difficulty, score);
        return new GenResult(items, true);
    }

    /**
     * 主观题辅助评分。
     */
    public AiGrade grade(Question question, String content, double fullScore, Long userId) {
        long start = System.currentTimeMillis();
        String prompt = PromptTemplates.gradeUser(question.getStem(), question.getAnswer(),
                question.getAnalysis(), content, fullScore);
        if (client.available()) {
            try {
                String raw = client.chat(PromptTemplates.GRADE_SYSTEM, prompt);
                JsonNode node = parseObject(raw);
                if (node != null && node.has("score")) {
                    double score = Math.max(0, Math.min(fullScore, node.path("score").asDouble()));
                    String reason = node.path("reason").asText("模型未给出理由");
                    double confidence = node.path("confidence").asDouble(0.7);
                    saveTask("GRADE", userId, "question", question.getId(), prompt, raw,
                            System.currentTimeMillis() - start, 0);
                    return new AiGrade(round(score), reason, confidence, false);
                }
            } catch (Exception e) {
                log.warn("大模型评分失败，转本地规则引擎：{}", e.getMessage());
                saveTask("GRADE", userId, "question", question.getId(), prompt, e.getMessage(),
                        System.currentTimeMillis() - start, 1);
            }
        }
        return localEngine.grade(question, content, fullScore);
    }

    /**
     * 生成学情诊断建议。
     */
    public String advice(String studentName, String examTitle, double score, double fullScore,
                         String weakPoints, String strongPoints, int rank, int total, Long userId) {
        long start = System.currentTimeMillis();
        String prompt = PromptTemplates.adviceUser(studentName, examTitle, score, fullScore,
                weakPoints, strongPoints, rank, total);
        if (client.available()) {
            try {
                String raw = client.chat(PromptTemplates.ADVICE_SYSTEM, prompt);
                saveTask("REPORT", userId, "exam", null, prompt, raw,
                        System.currentTimeMillis() - start, 0);
                return raw;
            } catch (Exception e) {
                log.warn("大模型学情诊断失败：{}", e.getMessage());
                saveTask("REPORT", userId, "exam", null, prompt, e.getMessage(),
                        System.currentTimeMillis() - start, 1);
            }
        }
        return localAdvice(studentName, score, fullScore, weakPoints, strongPoints, rank, total);
    }

    /**
     * 课程答疑，先检索题库解析作为上下文。
     */
    public String tutor(String question, Long userId) {
        List<Question> candidates = questionMapper.selectList(new LambdaQueryWrapper<Question>()
                .eq(Question::getStatus, 1).last("limit 200"));
        String context = localEngine.buildTutorContext(question, candidates);
        long start = System.currentTimeMillis();
        if (client.available()) {
            try {
                String raw = client.chat(PromptTemplates.TUTOR_SYSTEM,
                        PromptTemplates.tutorUser(question, context));
                saveTask("CHAT", userId, "question", null, question, raw,
                        System.currentTimeMillis() - start, 0);
                return raw;
            } catch (Exception e) {
                log.warn("大模型答疑失败：{}", e.getMessage());
                saveTask("CHAT", userId, "question", null, question, e.getMessage(),
                        System.currentTimeMillis() - start, 1);
            }
        }
        return localEngine.tutor(question, context);
    }

    private String localAdvice(String studentName, double score, double fullScore,
                               String weakPoints, String strongPoints, int rank, int total) {
        double rate = fullScore == 0 ? 0 : score / fullScore;
        StringBuilder sb = new StringBuilder();
        if (rate >= 0.85) {
            sb.append("本次成绩处于班级前列，基础概念与常见题型的掌握比较扎实。");
        } else if (rate >= 0.6) {
            sb.append("本次成绩达到及格水平，基本概念已经建立，但在综合运用上还有明显提升空间。");
        } else {
            sb.append("本次成绩偏低，说明核心概念尚未形成稳定的理解，需要先回到教材补齐基础。");
        }
        sb.append("排名 ").append(rank).append("/").append(total).append("，");
        sb.append("掌握较好的部分是").append(strongPoints == null || strongPoints.isBlank() ? "基础记忆类题目" : strongPoints).append("。");
        if (weakPoints != null && !weakPoints.isBlank()) {
            sb.append("失分主要集中在").append(weakPoints).append("，建议先把这部分的概念图和流程梳理一遍，");
            sb.append("再针对性做 10 道同知识点练习，做完后对照解析逐条核对要点。");
        } else {
            sb.append("建议保持每周一次的错题复盘，把做错的题目按知识点归类。");
        }
        if (rate < 0.6) {
            sb.append("另外，简答题失分往往不是不会，而是要点写不全，答题时按“定义—目的—做法”分点书写。");
        }
        return sb.toString();
    }

    private List<GeneratedQuestion> parseQuestions(String raw, String kpName, String type) {
        String json = extractJson(raw, '[');
        List<GeneratedQuestion> list = new ArrayList<>();
        try {
            JsonNode arr = objectMapper.readTree(json);
            for (JsonNode n : arr) {
                GeneratedQuestion g = new GeneratedQuestion();
                g.setType(n.path("type").asText(type == null ? "SINGLE" : type).toUpperCase());
                g.setStem(n.path("stem").asText());
                JsonNode opts = n.path("options");
                g.setOptions(opts.isMissingNode() || opts.isNull() ? null : opts.toString());
                g.setAnswer(n.path("answer").asText());
                g.setAnalysis(n.path("analysis").asText(""));
                g.setDifficulty(n.path("difficulty").asInt(3));
                g.setScore(n.path("score").asDouble(2));
                g.setKpName(kpName);
                if (g.getStem() != null && !g.getStem().isBlank()) {
                    list.add(g);
                }
            }
        } catch (Exception e) {
            log.warn("模型返回内容解析失败：{}", e.getMessage());
        }
        return list;
    }

    private JsonNode parseObject(String raw) {
        try {
            return objectMapper.readTree(extractJson(raw, '{'));
        } catch (Exception e) {
            return null;
        }
    }

    /** 去除 Markdown 代码块包裹，截取第一个 JSON 结构。 */
    private String extractJson(String raw, char open) {
        if (raw == null) {
            return "null";
        }
        String s = raw.trim();
        int fence = s.indexOf("```");
        if (fence >= 0) {
            s = s.substring(fence + 3);
            if (s.startsWith("json")) {
                s = s.substring(4);
            }
            int end = s.indexOf("```");
            if (end > 0) {
                s = s.substring(0, end);
            }
            s = s.trim();
        }
        int start = s.indexOf(open);
        if (start < 0) {
            return s;
        }
        char close = open == '[' ? ']' : '}';
        int depth = 0;
        for (int i = start; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == open) {
                depth++;
            } else if (c == close) {
                depth--;
                if (depth == 0) {
                    return s.substring(start, i + 1);
                }
            }
        }
        return s.substring(start);
    }

    private void saveTask(String type, Long userId, String refType, Long refId,
                          String prompt, String response, long latency, int fallback) {
        try {
            LlmTask t = new LlmTask();
            t.setTaskType(type);
            t.setUserId(userId);
            t.setRefType(refType);
            t.setRefId(refId);
            t.setPrompt(truncate(prompt));
            t.setResponse(truncate(response));
            t.setModel(client.available() ? client.modelName() : "local-rule-engine");
            t.setStatus(fallback == 1 ? 0 : 1);
            t.setLatencyMs((int) latency);
            t.setFallback(fallback);
            t.setCreatedAt(LocalDateTime.now());
            llmTaskMapper.insert(t);
        } catch (Exception e) {
            log.warn("写入模型调用记录失败：{}", e.getMessage());
        }
    }

    private String truncate(String s) {
        if (s == null) {
            return null;
        }
        return s.length() > 2000 ? s.substring(0, 2000) + "..." : s;
    }

    private String typeName(String type) {
        return switch (type == null ? "" : type) {
            case "SINGLE" -> "单选题";
            case "MULTI" -> "多选题";
            case "JUDGE" -> "判断题";
            case "BLANK" -> "填空题";
            case "SHORT" -> "简答题";
            default -> "综合题";
        };
    }

    private double round(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
