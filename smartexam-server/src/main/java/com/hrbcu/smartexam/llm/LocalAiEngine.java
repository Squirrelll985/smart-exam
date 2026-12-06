package com.hrbcu.smartexam.llm;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hrbcu.smartexam.common.JsonUtil;
import com.hrbcu.smartexam.entity.KnowledgePoint;
import com.hrbcu.smartexam.entity.Question;
import com.hrbcu.smartexam.entity.Subject;
import com.hrbcu.smartexam.mapper.KnowledgePointMapper;
import com.hrbcu.smartexam.mapper.QuestionMapper;
import com.hrbcu.smartexam.mapper.SubjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;

/**
 * 本地规则引擎。未配置大模型密钥或调用失败时接管命题、评分、答疑任务，
 * 保证系统在这些能力上不出现空白页面。
 */
@Component
@RequiredArgsConstructor
public class LocalAiEngine {

    private final QuestionMapper questionMapper;
    private final KnowledgePointMapper kpMapper;
    private final SubjectMapper subjectMapper;
    private final Random random = new Random();

    /**
     * 从同知识点题库中检索题目并改造为变式题：重排选项、调整难度标注。
     */
    public List<GeneratedQuestion> generate(Long subjectId, Long kpId, String type, int count,
                                            Integer difficulty, double score) {
        LambdaQueryWrapper<Question> qw = new LambdaQueryWrapper<Question>()
                .eq(Question::getSubjectId, subjectId)
                .eq(Question::getStatus, 1);
        if (kpId != null) {
            qw.eq(Question::getKpId, kpId);
        }
        if (type != null && !type.isBlank()) {
            qw.eq(Question::getType, type);
        }
        List<Question> pool = questionMapper.selectList(qw);
        if (pool.isEmpty() && kpId != null) {
            pool = questionMapper.selectList(new LambdaQueryWrapper<Question>()
                    .eq(Question::getSubjectId, subjectId).eq(Question::getStatus, 1));
        }
        Collections.shuffle(pool, random);
        String kpName = kpId != null ? kpMapper.selectById(kpId) == null
                ? "综合" : kpMapper.selectById(kpId).getName() : "综合";
        Subject subject = subjectMapper.selectById(subjectId);

        List<GeneratedQuestion> result = new ArrayList<>();
        for (int i = 0; i < count && i < pool.size(); i++) {
            Question q = pool.get(i);
            GeneratedQuestion g = new GeneratedQuestion();
            g.setType(q.getType());
            g.setStem(q.getStem());
            g.setAnswer(q.getAnswer());
            g.setAnalysis(q.getAnalysis());
            g.setDifficulty(difficulty == null || difficulty == 0 ? q.getDifficulty() : difficulty);
            g.setScore(score > 0 ? score : q.getScore().doubleValue());
            g.setKpName(kpName);
            if (q.getOptions() != null && !q.getOptions().isBlank()) {
                g.setOptions(shuffleOptions(q.getOptions(), q.getAnswer()));
                g.setAnswer(remapAnswer(q.getOptions(), g.getOptions(), q.getAnswer()));
            }
            result.add(g);
        }
        if (result.size() < count) {
            result.addAll(templateItems(subject == null ? "本课程" : subject.getName(), kpName,
                    type, count - result.size(), difficulty, score));
        }
        return result;
    }

    /** 重排选项顺序，返回新的选项 JSON。 */
    private String shuffleOptions(String optionsJson, String answer) {
        List<Map<String, String>> opts = new ArrayList<>(JsonUtil.toOptionList(optionsJson));
        if (opts.size() < 2) {
            return optionsJson;
        }
        List<Map<String, String>> texts = opts.stream()
                .map(o -> Map.of("text", o.getOrDefault("text", "")))
                .collect(Collectors.toList());
        Collections.shuffle(texts, random);
        List<Map<String, String>> rebuilt = new ArrayList<>();
        for (int i = 0; i < texts.size(); i++) {
            Map<String, String> m = new LinkedHashMap<>();
            m.put("key", String.valueOf((char) ('A' + i)));
            m.put("text", texts.get(i).get("text"));
            rebuilt.add(m);
        }
        return JsonUtil.toJson(rebuilt);
    }

    /** 选项重排后同步改写答案字母。 */
    private String remapAnswer(String oldOptionsJson, String newOptionsJson, String answer) {
        if (answer == null || answer.isBlank()) {
            return answer;
        }
        List<Map<String, String>> oldOpts = JsonUtil.toOptionList(oldOptionsJson);
        List<Map<String, String>> newOpts = JsonUtil.toOptionList(newOptionsJson);
        StringBuilder sb = new StringBuilder();
        for (char c : answer.replaceAll("[^A-Za-z]", "").toCharArray()) {
            String letter = String.valueOf(c).toUpperCase();
            String text = oldOpts.stream()
                    .filter(o -> letter.equals(o.get("key")))
                    .map(o -> o.get("text")).findFirst().orElse(null);
            String newKey = newOpts.stream()
                    .filter(o -> o.get("text").equals(text))
                    .map(o -> o.get("key")).findFirst().orElse(letter);
            sb.append(newKey);
        }
        return sb.length() == 0 ? answer : sb.toString();
    }

    /** 题库不足时按知识点名称生成模板题，仅用于演示与兜底。 */
    private List<GeneratedQuestion> templateItems(String subject, String kp, String type,
                                                  int count, Integer difficulty, double score) {
        List<GeneratedQuestion> list = new ArrayList<>();
        String t = type == null || type.isBlank() ? "SHORT" : type;
        for (int i = 0; i < count; i++) {
            GeneratedQuestion g = new GeneratedQuestion();
            g.setType(t);
            g.setDifficulty(difficulty == null || difficulty == 0 ? 3 : difficulty);
            g.setScore(score > 0 ? score : 2);
            g.setKpName(kp);
            switch (t) {
                case "JUDGE" -> {
                    g.setStem("判断下列说法是否正确：" + kp + "是" + subject + "课程中需要重点掌握的内容，"
                            + "其相关方法在项目实践中直接影响工作产品的质量。");
                    g.setAnswer("正确");
                    g.setAnalysis("考查对" + kp + "在课程体系中地位的把握。");
                }
                case "BLANK" -> {
                    g.setStem("在" + subject + "中，" + kp + "的主要作用体现在________和________两个方面。");
                    g.setAnswer("提高工作产品的可验证性||降低后期维护成本");
                    g.setAnalysis("考查" + kp + "的作用，答案需覆盖两个要点。");
                }
                case "SHORT" -> {
                    g.setStem("简述" + subject + "中" + kp + "的含义，并说明它在实际项目中的作用。");
                    g.setAnswer("给出" + kp + "的定义；说明其目标；说明其在项目中的具体作用");
                    g.setAnalysis("按定义、目标、作用三个层次给分。");
                }
                default -> {
                    g.setStem("关于" + subject + "中的" + kp + "，下列说法正确的是（ ）。");
                    g.setOptions(JsonUtil.toJson(List.of(
                            Map.of("key", "A", "text", kp + "只适用于小型项目"),
                            Map.of("key", "B", "text", kp + "是保证工作产品质量的重要手段"),
                            Map.of("key", "C", "text", kp + "可以完全替代测试工作"),
                            Map.of("key", "D", "text", kp + "与项目规模无关"))));
                    g.setAnswer("B");
                    g.setAnalysis("考查对" + kp + "定位的理解。");
                }
            }
            list.add(g);
        }
        return list;
    }

    /**
     * 关键点覆盖度评分：把参考答案拆成要点，统计学生作答命中的比例。
     */
    public AiGrade grade(Question question, String content, double fullScore) {
        String stu = normalize(content);
        String std = question.getAnswer() == null ? "" : question.getAnswer();
        if (stu.isBlank()) {
            return new AiGrade(0, "未作答，按零分处理。", 0.95, true);
        }
        List<String> points = splitPoints(std);
        if (points.isEmpty()) {
            points = List.of(normalize(std));
        }
        int hit = 0;
        List<String> missed = new ArrayList<>();
        for (String p : points) {
            if (p.isBlank()) {
                continue;
            }
            if (stu.contains(p) || p.contains(stu)) {
                hit++;
            } else if (similarity(stu, p) >= 0.55) {
                hit++;
            } else if (stu.contains(p.substring(0, Math.min(4, p.length())))) {
                hit++;
            } else {
                missed.add(p);
            }
        }
        double coverage = points.isEmpty() ? 0 : (double) hit / points.size();
        double base = 0.3 + 0.7 * coverage;
        double score = Math.round(fullScore * base * 10.0) / 10.0;
        if (normalize(content).length() < 8) {
            score = Math.min(score, fullScore * 0.3);
        }
        score = Math.max(0, Math.min(fullScore, score));
        StringBuilder reason = new StringBuilder();
        reason.append("参考答案共 ").append(points.size()).append(" 个要点，作答命中 ").append(hit).append(" 个。");
        if (!missed.isEmpty() && missed.size() <= 2) {
            reason.append("未覆盖：").append(String.join("、", missed)).append("。");
        }
        reason.append("建议分值 ").append(String.format("%.1f", score)).append(" 分，请结合表述准确性复核。");
        double confidence = Math.min(0.92, 0.5 + 0.4 * coverage);
        return new AiGrade(score, reason.toString(), confidence, true);
    }

    /** 从题库检索与提问最相近的题目解析，作为答疑上下文。 */
    public String buildTutorContext(String question, List<Question> candidates) {
        String target = normalize(question);
        return candidates.stream()
                .map(q -> Map.entry(similarity(target, normalize(q.getStem()) + normalize(q.getAnalysis())), q))
                .filter(e -> e.getKey() > 0.05)
                .sorted((a, b) -> Double.compare(b.getKey(), a.getKey()))
                .limit(3)
                .map(e -> "题目：" + e.getValue().getStem() + "\n解析：" +
                        (e.getValue().getAnalysis() == null ? "无" : e.getValue().getAnalysis()))
                .collect(Collectors.joining("\n\n"));
    }

    /** 本地答疑：把检索到的解析改写成口语化回答。 */
    public String tutor(String question, String context) {
        if (context == null || context.isBlank()) {
            return "这个问题在课程资料里没有直接对应的记录。建议先明确你关注的是概念定义、方法步骤还是适用场景，"
                    + "我可以按知识点分别说明；也可以把题目原文贴出来，我按参考答案的要点解释。";
        }
        String first = context.split("\n\n")[0].replace("题目：", "").replace("解析：", "。解析：");
        return "从课程资料看，这个问题可以对应到：" + first + "\n\n如果用于答题，建议按“定义—目的—做法—注意点”"
                + "四层来组织表述，评分时主要看要点是否齐全。";
    }

    public static List<String> splitPoints(String answer) {
        if (answer == null || answer.isBlank()) {
            return List.of();
        }
        String[] parts = answer.split("[；;、。\\n]|\\|\\|");
        List<String> list = new ArrayList<>();
        for (String p : parts) {
            String norm = normalize(p);
            if (norm.length() >= 2) {
                list.add(norm);
            }
        }
        return list;
    }

    public static String normalize(String s) {
        if (s == null) {
            return "";
        }
        return s.replaceAll("[\\s\\p{Punct}，。；：、！“”‘’（）《》【】]", "").toLowerCase();
    }

    /** 字符二元组 Jaccard 相似度，用于查重与检索。 */
    public static double similarity(String a, String b) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) {
            return 0;
        }
        if (a.equals(b)) {
            return 1;
        }
        List<String> ga = grams(a);
        List<String> gb = grams(b);
        long inter = ga.stream().filter(gb::contains).count();
        long union = ga.size() + gb.size() - inter;
        return union == 0 ? 0 : (double) inter / union;
    }

    private static List<String> grams(String s) {
        List<String> list = new ArrayList<>();
        for (int i = 0; i < s.length() - 1; i++) {
            list.add(s.substring(i, i + 2));
        }
        if (list.isEmpty()) {
            list.add(s);
        }
        return list;
    }
}
