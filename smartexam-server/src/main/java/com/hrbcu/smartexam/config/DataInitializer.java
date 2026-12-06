package com.hrbcu.smartexam.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hrbcu.smartexam.common.JsonUtil;
import com.hrbcu.smartexam.entity.AnswerRecord;
import com.hrbcu.smartexam.entity.ClassStudent;
import com.hrbcu.smartexam.entity.Exam;
import com.hrbcu.smartexam.entity.ExamRecord;
import com.hrbcu.smartexam.entity.KnowledgePoint;
import com.hrbcu.smartexam.entity.Notice;
import com.hrbcu.smartexam.entity.OperationLog;
import com.hrbcu.smartexam.entity.Paper;
import com.hrbcu.smartexam.entity.PaperQuestion;
import com.hrbcu.smartexam.entity.Question;
import com.hrbcu.smartexam.entity.Subject;
import com.hrbcu.smartexam.entity.SysClass;
import com.hrbcu.smartexam.entity.SysUser;
import com.hrbcu.smartexam.mapper.AnswerRecordMapper;
import com.hrbcu.smartexam.mapper.ClassStudentMapper;
import com.hrbcu.smartexam.mapper.ExamMapper;
import com.hrbcu.smartexam.mapper.ExamRecordMapper;
import com.hrbcu.smartexam.mapper.KnowledgePointMapper;
import com.hrbcu.smartexam.mapper.NoticeMapper;
import com.hrbcu.smartexam.mapper.OperationLogMapper;
import com.hrbcu.smartexam.mapper.PaperMapper;
import com.hrbcu.smartexam.mapper.PaperQuestionMapper;
import com.hrbcu.smartexam.mapper.QuestionMapper;
import com.hrbcu.smartexam.mapper.SubjectMapper;
import com.hrbcu.smartexam.mapper.SysClassMapper;
import com.hrbcu.smartexam.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 首次启动时写入演示数据。数据库已有用户时不做任何处理，避免重复写入。
 * 演示数据覆盖两个科目、两个班级、四场不同状态的考试，便于直接展示各项功能。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements ApplicationRunner {

    private static final String[] STUDENT_NAMES = {
            "赵毅然", "钱思远", "孙浩然", "李梦琪", "周子涵", "吴宇轩", "郑文博", "王佳怡",
            "冯俊杰", "陈雨欣", "褚明哲", "卫子豪", "蒋欣然", "沈嘉禾", "韩雪松", "杨博文",
            "朱婉清", "秦子昂", "许书瑶", "何梓宁", "吕承泽", "施若涵", "张一诺", "孔令仪",
            "曹锦程", "严晨曦", "华文昊", "金若曦", "魏思源", "陶雨桐"
    };

    private final SysUserMapper userMapper;
    private final SysClassMapper classMapper;
    private final ClassStudentMapper classStudentMapper;
    private final SubjectMapper subjectMapper;
    private final KnowledgePointMapper kpMapper;
    private final QuestionMapper questionMapper;
    private final PaperMapper paperMapper;
    private final PaperQuestionMapper paperQuestionMapper;
    private final ExamMapper examMapper;
    private final ExamRecordMapper recordMapper;
    private final AnswerRecordMapper answerMapper;
    private final NoticeMapper noticeMapper;
    private final OperationLogMapper logMapper;
    private final PasswordEncoder passwordEncoder;

    private final Random random = new Random(20261120L);
    private final Map<String, Long> kpIndex = new LinkedHashMap<>();
    private final Map<String, Long> subjectIndex = new LinkedHashMap<>();
    private final Map<String, Long> classIndex = new LinkedHashMap<>();

    @Override
    @Transactional
    @lombok.SneakyThrows
    public void run(ApplicationArguments args) {
        if (userMapper.selectCount(null) > 0) {
            return;
        }
        log.info("检测到空数据库，开始写入课程设计演示数据");
        String pwd = passwordEncoder.encode(System.getenv("DEMO_ACCOUNT_PASSWORD"));
        seedSubjectsAndPoints();
        List<SysUser> students = seedUsers(pwd);
        seedClasses(students);
        List<Question> questions = seedQuestions(pwd);
        Map<String, Paper> papers = seedPapers(questions, pwd);
        seedExams(papers, students);
        seedNoticesAndLogs();
        log.info("演示数据写入完成：{} 个用户，{} 道题目", userMapper.selectCount(null), questionMapper.selectCount(null));
    }

    private void seedSubjectsAndPoints() {
        Subject se = new Subject();
        se.setName("软件工程");
        se.setCode("SE");
        se.setDescription("面向计算机类专业的软件工程核心课程，覆盖需求、设计、测试与项目管理。");
        subjectMapper.insert(se);
        Subject db = new Subject();
        db.setName("数据库原理");
        db.setCode("DB");
        db.setDescription("数据库系统概论课程，重点讲授关系模型、SQL、规范化与事务处理。");
        subjectMapper.insert(db);
        subjectIndex.put("SE", se.getId());
        subjectIndex.put("DB", db.getId());

        String[] sePoints = {"需求工程", "结构化分析", "结构化设计", "面向对象方法", "软件测试",
                "软件维护", "项目管理", "软件质量"};
        String[] dbPoints = {"关系模型", "规范化理论", "SQL语言", "索引与查询优化",
                "事务与并发控制", "数据库设计", "完整性约束"};
        int order = 1;
        for (String p : sePoints) {
            kpIndex.put("SE/" + p, insertKp(se.getId(), p, order++));
        }
        for (String p : dbPoints) {
            kpIndex.put("DB/" + p, insertKp(db.getId(), p, order++));
        }
    }

    private Long insertKp(Long subjectId, String name, int order) {
        KnowledgePoint kp = new KnowledgePoint();
        kp.setSubjectId(subjectId);
        kp.setName(name);
        kp.setParentId(0L);
        kp.setWeight(BigDecimal.valueOf(order % 3 == 0 ? 1.2 : 1.0).setScale(2, RoundingMode.HALF_UP));
        kpMapper.insert(kp);
        return kp.getId();
    }

    private List<SysUser> seedUsers(String encodedPwd) {
        insertUser("admin", "王立新", "ADMIN", "admin@hrbcu.edu.cn", encodedPwd);
        insertUser("teacher01", "张必英", "TEACHER", "zhangbiying@hrbcu.edu.cn", encodedPwd);
        insertUser("teacher02", "刘晓东", "TEACHER", "liuxiaodong@hrbcu.edu.cn", encodedPwd);
        List<SysUser> students = new ArrayList<>();
        for (int i = 0; i < STUDENT_NAMES.length; i++) {
            int classNo = i < 15 ? 1 : 2;
            int seq = i < 15 ? i + 1 : i - 14;
            String username = String.format("stu2023%02d%02d", classNo, seq);
            students.add(insertUser(username, STUDENT_NAMES[i], "STUDENT",
                    username + "@stu.hrbcu.edu.cn", encodedPwd));
        }
        return students;
    }

    private SysUser insertUser(String username, String realName, String role, String email, String pwd) {
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPassword(pwd);
        user.setRealName(realName);
        user.setRole(role);
        user.setEmail(email);
        user.setPhone("1380000" + String.format("%04d", username.hashCode() & 0x7fff % 10000));
        user.setStatus(1);
        userMapper.insert(user);
        return user;
    }

    private void seedClasses(List<SysUser> students) {
        Long teacher1 = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, "teacher01")).getId();
        Long teacher2 = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, "teacher02")).getId();
        SysClass c1 = new SysClass();
        c1.setName("计算机2301班");
        c1.setGrade("2023级");
        c1.setMajor("计算机科学与技术");
        c1.setTeacherId(teacher1);
        classMapper.insert(c1);
        SysClass c2 = new SysClass();
        c2.setName("计算机2302班");
        c2.setGrade("2023级");
        c2.setMajor("软件工程");
        c2.setTeacherId(teacher2);
        classMapper.insert(c2);
        classIndex.put("2301", c1.getId());
        classIndex.put("2302", c2.getId());

        for (int i = 0; i < students.size(); i++) {
            ClassStudent cs = new ClassStudent();
            cs.setClassId(i < 15 ? c1.getId() : c2.getId());
            cs.setStudentId(students.get(i).getId());
            classStudentMapper.insert(cs);
        }
    }

    private List<Question> seedQuestions(String pwd) throws Exception {
        List<Question> list = new ArrayList<>();
        Long teacherId = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, "teacher01")).getId();
        ClassPathResource resource = new ClassPathResource("seed/questions.tsv");
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                String[] f = line.split("\t", -1);
                String code = f[0];
                Question q = new Question();
                q.setSubjectId(subjectIndex.get(code));
                q.setKpId(kpIndex.get(code + "/" + f[1]));
                q.setType(f[2]);
                q.setStem(f[3]);
                q.setOptions(buildOptions(f[2], f[4], f[5], f[6], f[7]));
                String answer = f[8].trim();
                if ("JUDGE".equals(f[2])) {
                    answer = "正确".equals(answer) ? "A" : "B";
                }
                q.setAnswer(answer);
                q.setAnalysis(f[9]);
                q.setDifficulty(Integer.parseInt(f[10].trim()));
                q.setScore(new BigDecimal(f[11].trim()));
                q.setSource("MANUAL");
                q.setStatus(1);
                q.setCreatorId(teacherId);
                q.setUsedCount(0);
                questionMapper.insert(q);
                list.add(q);
            }
        }
        return list;
    }

    private String buildOptions(String type, String... opts) {
        if ("BLANK".equals(type) || "SHORT".equals(type)) {
            return null;
        }
        List<Map<String, String>> options = new ArrayList<>();
        String[] keys = {"A", "B", "C", "D"};
        for (int i = 0; i < opts.length; i++) {
            if (opts[i] == null || opts[i].isBlank()) {
                continue;
            }
            Map<String, String> m = new LinkedHashMap<>();
            m.put("key", keys[i]);
            m.put("text", opts[i].trim());
            options.add(m);
        }
        return JsonUtil.toJson(options);
    }

    private Map<String, Paper> seedPapers(List<Question> questions, String pwd) {
        Long teacher1 = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, "teacher01")).getId();
        Long teacher2 = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, "teacher02")).getId();

        Paper p1 = createPaper("软件工程期中测验（闭卷）", "SE", 90,
                filter(questions, "SE", true), teacher1);
        Paper p2 = createPaper("数据库原理单元测验", "DB", 60,
                filter(questions, "DB", true), teacher2);
        Paper p3 = createPaper("软件工程期末模拟卷", "SE", 90,
                filter(questions, "SE", false), teacher1);
        Map<String, Paper> map = new LinkedHashMap<>();
        map.put("P1", p1);
        map.put("P2", p2);
        map.put("P3", p3);
        return map;
    }

    /** 按科目筛选题目；full 为 false 时只取一半，用于生成难度不同的第二套卷。 */
    private List<Question> filter(List<Question> questions, String code, boolean full) {
        Long subjectId = subjectIndex.get(code);
        List<Question> list = new ArrayList<>();
        int i = 0;
        for (Question q : questions) {
            if (!q.getSubjectId().equals(subjectId)) {
                continue;
            }
            if (full || i % 2 == 0) {
                list.add(q);
            }
            i++;
        }
        return list;
    }

    private Paper createPaper(String title, String code, int duration, List<Question> questions, Long creatorId) {
        BigDecimal total = BigDecimal.ZERO;
        for (Question q : questions) {
            total = total.add(q.getScore());
        }
        Paper paper = new Paper();
        paper.setTitle(title);
        paper.setSubjectId(subjectIndex.get(code));
        paper.setTotalScore(total);
        paper.setDuration(duration);
        paper.setQuestionCount(questions.size());
        paper.setStrategy(JsonUtil.toJson(Map.of("mode", "manual", "note", "课程设计演示数据")));
        paper.setCreatorId(creatorId);
        paper.setStatus(1);
        paperMapper.insert(paper);
        int sort = 1;
        for (Question q : questions) {
            PaperQuestion pq = new PaperQuestion();
            pq.setPaperId(paper.getId());
            pq.setQuestionId(q.getId());
            pq.setScore(q.getScore());
            pq.setSort(sort++);
            paperQuestionMapper.insert(pq);
            Question patch = new Question();
            patch.setId(q.getId());
            patch.setUsedCount((q.getUsedCount() == null ? 0 : q.getUsedCount()) + 1);
            questionMapper.updateById(patch);
            q.setUsedCount(patch.getUsedCount());
        }
        return paper;
    }

    private void seedExams(Map<String, Paper> papers, List<SysUser> students) {
        List<SysUser> class2301 = students.subList(0, 15);
        List<SysUser> class2302 = students.subList(15, 30);

        LocalDateTime now = LocalDateTime.now();

        // 已结束并完成阅卷的考试，用于成绩分析
        Exam e1 = createExam("软件工程期中测验", papers.get("P1"), classIndex.get("2301"),
                now.minusDays(10).withHour(14).withMinute(0).withSecond(0).withNano(0),
                now.minusDays(10).withHour(15).withMinute(30).withSecond(0).withNano(0), 90, 3);
        fillRecords(e1, class2301, true, true);

        // 正在进行中的考试，学生端可进入答题
        Exam e2 = createExam("数据库原理单元测验", papers.get("P2"), classIndex.get("2301"),
                now.minusHours(1), now.plusDays(2).withHour(21).withMinute(0).withSecond(0).withNano(0), 60, 1);
        fillRecords(e2, class2301, false, false);

        // 已交卷但主观题未阅，用于阅卷中心演示
        Exam e3 = createExam("软件工程期末模拟卷", papers.get("P3"), classIndex.get("2302"),
                now.minusDays(3).withHour(9).withMinute(0).withSecond(0).withNano(0),
                now.minusDays(3).withHour(11).withMinute(0).withSecond(0).withNano(0), 120, 3);
        fillRecords(e3, class2302, true, false);

        // 草稿状态，用于演示发布流程
        createExam("数据库原理阶段测验", papers.get("P2"), classIndex.get("2302"),
                now.plusDays(5).withHour(14).withMinute(0).withSecond(0).withNano(0),
                now.plusDays(5).withHour(15).withMinute(0).withSecond(0).withNano(0), 60, 0);
    }

    private Exam createExam(String title, Paper paper, Long classId, LocalDateTime start,
                            LocalDateTime end, int duration, int status) {
        Long creatorId = paper.getCreatorId();
        Exam exam = new Exam();
        exam.setTitle(title);
        exam.setPaperId(paper.getId());
        exam.setClassId(classId);
        exam.setStartTime(start);
        exam.setEndTime(end);
        exam.setDuration(duration);
        exam.setStatus(status);
        exam.setAntiCheat(JsonUtil.toJson(Map.of("switchLimit", 5, "limitCopy", true)));
        exam.setCreatorId(creatorId);
        examMapper.insert(exam);
        return exam;
    }

    /**
     * 按学生能力值生成作答记录：能力越高答对概率越大，简答题按要点覆盖给分。
     * 这样做出的成绩分布与分析结果与真实班级情况接近，图表不会出现明显失真。
     */
    private void fillRecords(Exam exam, List<SysUser> students, boolean submitted, boolean graded) {
        List<PaperQuestion> pqs = paperQuestionMapper.selectList(new LambdaQueryWrapper<PaperQuestion>()
                .eq(PaperQuestion::getPaperId, exam.getPaperId())
                .orderByAsc(PaperQuestion::getSort));
        int submittedCount = submitted ? students.size() : 0;
        for (int i = 0; i < students.size(); i++) {
            SysUser student = students.get(i);
            double ability = 0.42 + (i * 0.035) % 0.5 + random.nextDouble() * 0.06;
            ExamRecord record = new ExamRecord();
            record.setExamId(exam.getId());
            record.setStudentId(student.getId());
            record.setClassId(exam.getClassId());
            record.setSwitchCount(i % 7 == 0 ? 1 : 0);
            if (i < submittedCount) {
                record.setStartTime(exam.getStartTime().plusMinutes(i % 5));
                record.setSubmitTime(exam.getStartTime().plusMinutes(40 + i));
                record.setDurationSec((40 + i) * 60);
                record.setStatus(graded ? 2 : 1);
            } else {
                record.setStatus(0);
            }
            recordMapper.insert(record);
            if (i >= submittedCount) {
                continue;
            }
            BigDecimal objective = BigDecimal.ZERO;
            BigDecimal subjective = BigDecimal.ZERO;
            for (PaperQuestion pq : pqs) {
                Question q = questionMapper.selectById(pq.getQuestionId());
                AnswerRecord ar = new AnswerRecord();
                ar.setRecordId(record.getId());
                ar.setExamId(exam.getId());
                ar.setQuestionId(q.getId());
                BigDecimal full = pq.getScore();
                boolean correct = random.nextDouble() < ability;
                switch (q.getType()) {
                    case "SINGLE", "MULTI", "JUDGE" -> {
                        ar.setContent(correct ? q.getAnswer() : wrongOption(q.getAnswer()));
                        ar.setScore(correct ? full : BigDecimal.ZERO);
                        ar.setAutoScored(1);
                        objective = objective.add(ar.getScore());
                    }
                    case "BLANK" -> {
                        ar.setContent(correct ? q.getAnswer().replace("||", "||")
                                : blankWrong(q.getAnswer()));
                        BigDecimal sc = correct ? full : (random.nextDouble() < 0.3
                                ? full.multiply(new BigDecimal("0.5")) : BigDecimal.ZERO);
                        ar.setScore(sc);
                        ar.setAutoScored(1);
                        objective = objective.add(sc);
                    }
                    default -> {
                        ar.setContent(shortAnswer(q, ability));
                        BigDecimal sc = BigDecimal.valueOf(full.doubleValue() * (0.35 + 0.6 * ability))
                                .setScale(1, RoundingMode.HALF_UP);
                        if (graded) {
                            ar.setScore(sc);
                            ar.setAutoScored(0);
                            ar.setGradedBy(exam.getCreatorId());
                            ar.setGradedAt(record.getSubmitTime().plusHours(2));
                            ar.setComment(gradingComment(sc.doubleValue(), full.doubleValue()));
                            ar.setAiConfidence(new BigDecimal("0.78"));
                            subjective = subjective.add(sc);
                        }
                    }
                }
                answerMapper.insert(ar);
            }
            record.setObjectiveScore(objective);
            record.setSubjectiveScore(subjective);
            record.setTotalScore(objective.add(subjective));
            recordMapper.updateById(record);
        }
    }

    private String wrongOption(String answer) {
        if (answer == null) {
            return "A";
        }
        for (String k : new String[]{"A", "B", "C", "D"}) {
            if (!answer.contains(k)) {
                return k;
            }
        }
        return "A";
    }

    private String blankWrong(String answer) {
        String first = answer.split("\\|\\|")[0];
        return first.length() > 2 ? first.substring(0, 2) : "未作答";
    }

    private String shortAnswer(Question q, double ability) {
        String std = q.getAnswer() == null ? "" : q.getAnswer();
        String[] points = std.split("[；;]");
        if (ability > 0.85) {
            return std + "。整体上这一机制保证了工作产品在各阶段的一致性。";
        }
        if (ability > 0.6) {
            int keep = Math.max(1, points.length - 1);
            return String.join("；", java.util.Arrays.copyOfRange(points, 0, keep)) + "。";
        }
        if (ability > 0.45) {
            return points.length > 0 ? points[0] + "。" : "只记得大概意思。";
        }
        return "不太清楚，只写了个开头。";
    }

    private String gradingComment(double score, double full) {
        double rate = full == 0 ? 0 : score / full;
        if (rate >= 0.9) {
            return "要点齐全，表述准确。";
        }
        if (rate >= 0.7) {
            return "主要要点已答出，个别环节表述不够完整。";
        }
        if (rate >= 0.5) {
            return "答出部分要点，缺少关键步骤，注意按流程作答。";
        }
        return "要点缺失较多，建议回看教材相关章节。";
    }

    private void seedNoticesAndLogs() {
        Long adminId = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, "admin")).getId();
        String[][] notices = {
                {"第十一周教学安排说明", "本周进行软件开发综合课程设计，请各组在第 12 周周五前提交系统源码与设计报告，并在答辩前完成云端部署。"},
                {"期中考试阅卷完成", "软件工程期中测验成绩已发布，学生可在“我的成绩”中查看逐题解析与学情建议。"},
                {"系统维护通知", "平台将于本周日 22:00 至 23:00 进行数据库备份，期间可能出现短暂无法访问。"}
        };
        for (String[] n : notices) {
            Notice notice = new Notice();
            notice.setTitle(n[0]);
            notice.setContent(n[1]);
            notice.setAuthorId(adminId);
            notice.setStatus(1);
            notice.setCreatedAt(LocalDateTime.now().minusDays(random.nextInt(6)));
            noticeMapper.insert(notice);
        }
        String[][] logs = {
                {"admin", "发布公告", "NoticeController.create", "127.0.0.1"},
                {"teacher01", "发布考试", "ExamController.publish", "127.0.0.1"},
                {"teacher01", "批量阅卷", "GradingController.autoGrade", "127.0.0.1"},
                {"teacher02", "智能组卷", "PaperController.auto", "127.0.0.1"},
                {"admin", "新增用户", "UserController.create", "127.0.0.1"}
        };
        for (String[] l : logs) {
            SysUser u = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                    .eq(SysUser::getUsername, l[0]));
            OperationLog row = new OperationLog();
            row.setUserId(u == null ? null : u.getId());
            row.setUsername(l[0]);
            row.setAction(l[1]);
            row.setDetail(l[2]);
            row.setIp(l[3]);
            row.setCreatedAt(LocalDateTime.now().minusHours(random.nextInt(48)));
            logMapper.insert(row);
        }
    }
}
