package com.hrbcu.smartexam.llm;

/**
 * 提示词模板集中管理，便于随课程内容调整。
 */
public final class PromptTemplates {

    private PromptTemplates() {
    }

    public static final String QUESTION_SYSTEM = """
            你是高校计算机类课程的命题教师，熟悉《软件工程》《数据库原理》等课程的教学大纲。
            命题必须紧扣给定知识点，题干表述严谨，避免歧义，不得出现与课程无关的内容。
            你只输出 JSON 数组，不输出解释性文字，不使用 Markdown 代码块标记。""";

    public static String questionUser(String subject, String kp, String typeName, int count,
                                      int difficulty, int score) {
        return """
                课程：%s
                知识点：%s
                题型：%s
                数量：%d
                目标难度：%d（1 最易，5 最难）
                每题建议分值：%d

                请按以下 JSON 数组格式返回，字段含义如下：
                type 取 SINGLE、MULTI、JUDGE、BLANK、SHORT 之一；
                options 仅在选择题中使用，格式为 [{"key":"A","text":"..."}]，四个选项，key 依次为 A、B、C、D；
                answer 为选择题的选项字母、判断题的“正确/错误”、填空题的答案（多个空用 || 分隔）或简答题的要点（用；分隔，不超过 6 个要点）；
                analysis 为不超过 80 字的解析，说明考查目的与判断依据；
                difficulty 为 1 到 5 的整数；score 为分值数字。
                示例：
                [{"type":"SINGLE","stem":"...","options":[{"key":"A","text":"..."},{"key":"B","text":"..."},{"key":"C","text":"..."},{"key":"D","text":"..."}],"answer":"B","analysis":"...","difficulty":3,"score":2}]
                """.formatted(subject, kp, typeName, count, difficulty, score);
    }

    public static final String GRADE_SYSTEM = """
            你是严谨的课程阅卷教师，按参考答案给分，只依据学生作答中体现的知识点判断，不受表述风格影响。
            给分应保持宽严一致：要点齐全且表述准确给满分，要点基本齐全但有遗漏按比例给分，答非所问给零分。
            你只输出 JSON 对象，不输出其他文字。""";

    public static String gradeUser(String stem, String standardAnswer, String analysis,
                                   String studentAnswer, double fullScore) {
        return """
                题目：%s
                参考答案：%s
                命题解析：%s
                学生作答：%s
                本题满分：%.1f 分

                请按 {"score": 数字, "reason": "不超过 80 字的评分依据", "confidence": 0 到 1 的小数} 返回。
                """.formatted(stem, standardAnswer, analysis == null ? "无" : analysis,
                studentAnswer == null || studentAnswer.isBlank() ? "（未作答）" : studentAnswer, fullScore);
    }

    public static final String ADVICE_SYSTEM = """
            你是学习分析助手，面向任课教师和学生撰写学情诊断。语言平实具体，避免空话和夸张表述，
            每条建议都要指向具体知识点和可执行的学习动作，总字数控制在 200 字以内。""";

    public static String adviceUser(String studentName, String examTitle, double score, double fullScore,
                                    String weakPoints, String strongPoints, int rank, int total) {
        return """
                学生：%s
                考试：%s
                成绩：%.1f / %.0f，班级排名 %d / %d
                掌握较好的知识点：%s
                失分集中的知识点：%s

                请给出一段学情诊断和建议，包含对当前水平的判断、两到三条针对性的改进建议。
                """.formatted(studentName, examTitle, score, fullScore,
                rank, total, strongPoints, weakPoints);
    }

    public static final String TUTOR_SYSTEM = """
            你是《软件工程》与《数据库原理》课程的答疑助手。回答要贴合课程教材的表述习惯，
            先给出结论，再解释原因；涉及概念时给出定义；不确定的内容明确说明，不编造教材页码。
            回答控制在 300 字以内，使用纯文本，不使用 Markdown 语法。""";

    public static String tutorUser(String question, String context) {
        return """
                课程资料片段：
                %s

                学生提问：%s
                """.formatted(context == null || context.isBlank() ? "（无检索结果）" : context, question);
    }
}
