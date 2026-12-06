package com.hrbcu.smartexam.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hrbcu.smartexam.dto.UserVO;
import com.hrbcu.smartexam.entity.AnswerRecord;
import com.hrbcu.smartexam.entity.ClassStudent;
import com.hrbcu.smartexam.entity.Exam;
import com.hrbcu.smartexam.entity.ExamRecord;
import com.hrbcu.smartexam.entity.Paper;
import com.hrbcu.smartexam.entity.Question;
import com.hrbcu.smartexam.entity.SysClass;
import com.hrbcu.smartexam.mapper.AnswerRecordMapper;
import com.hrbcu.smartexam.mapper.ClassStudentMapper;
import com.hrbcu.smartexam.mapper.ExamMapper;
import com.hrbcu.smartexam.mapper.ExamRecordMapper;
import com.hrbcu.smartexam.mapper.PaperMapper;
import com.hrbcu.smartexam.mapper.QuestionMapper;
import com.hrbcu.smartexam.mapper.SysClassMapper;
import com.hrbcu.smartexam.mapper.SysUserMapper;
import com.hrbcu.smartexam.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 首页统计。按角色返回不同的指标卡、趋势与待办。
 */
@Service
@RequiredArgsConstructor
public class DashboardService {

    private final SysUserMapper userMapper;
    private final SysClassMapper classMapper;
    private final QuestionMapper questionMapper;
    private final PaperMapper paperMapper;
    private final ExamMapper examMapper;
    private final ExamRecordMapper recordMapper;
    private final AnswerRecordMapper answerMapper;
    private final ClassStudentMapper classStudentMapper;

    public Map<String, Object> stats(LoginUser user) {
        Map<String, Object> result = new LinkedHashMap<>();
        List<Map<String, Object>> cards = new ArrayList<>();
        switch (user.getRole()) {
            case "ADMIN" -> {
                cards.add(card("user", "平台用户", userMapper.selectCount(null), "人"));
                cards.add(card("class", "教学班级", classMapper.selectCount(null), "个"));
                cards.add(card("question", "题库题目", questionMapper.selectCount(null), "道"));
                cards.add(card("paper", "试卷", paperMapper.selectCount(null), "套"));
                cards.add(card("exam", "考试场次", examMapper.selectCount(null), "场"));
            }
            case "TEACHER" -> {
                Long myExams = examMapper.selectCount(new LambdaQueryWrapper<Exam>()
                        .eq(Exam::getCreatorId, user.getId()));
                cards.add(card("exam", "我安排的考试", myExams, "场"));
                cards.add(card("paper", "试卷", paperMapper.selectCount(new LambdaQueryWrapper<Paper>()
                        .eq(Paper::getCreatorId, user.getId())), "套"));
                cards.add(card("question", "题库题目", questionMapper.selectCount(null), "道"));
                cards.add(card("pending", "待阅主观题", pendingAnswers(user.getId()), "份"));
            }
            default -> {
                Long classId = classIdOf(user.getId());
                List<Exam> exams = classId == null ? List.of() : examMapper.selectList(
                        new LambdaQueryWrapper<Exam>().eq(Exam::getClassId, classId)
                                .ge(Exam::getStatus, 1));
                Map<Long, ExamRecord> records = recordMapper.selectList(new LambdaQueryWrapper<ExamRecord>()
                                .eq(ExamRecord::getStudentId, user.getId())).stream()
                        .collect(Collectors.toMap(ExamRecord::getExamId, r -> r, (a, b) -> a));
                long finished = records.values().stream().filter(r -> r.getStatus() != null && r.getStatus() >= 1).count();
                BigDecimal avg = records.values().stream()
                        .filter(r -> r.getStatus() != null && r.getStatus() >= 1)
                        .map(ExamRecord::getTotalScore)
                        .filter(s -> s != null)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                avg = finished == 0 ? BigDecimal.ZERO
                        : avg.divide(BigDecimal.valueOf(finished), 1, RoundingMode.HALF_UP);
                long available = exams.stream()
                        .filter(e -> !records.containsKey(e.getId()))
                        .filter(e -> e.getEndTime() == null || e.getEndTime().isAfter(LocalDateTime.now()))
                        .count();
                cards.add(card("available", "可参加考试", available, "场"));
                cards.add(card("finished", "已完成考试", finished, "场"));
                cards.add(card("avg", "平均分", avg, "分"));
            }
        }
        result.put("cards", cards);
        result.put("recentExams", recentExams(user));
        result.put("scoreTrend", trend(user));
        result.put("todos", todos(user));
        return result;
    }

    private Map<String, Object> card(String key, String label, Number value, String unit) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key);
        m.put("label", label);
        m.put("value", value);
        m.put("unit", unit);
        return m;
    }

    private List<Map<String, Object>> recentExams(LoginUser user) {
        LambdaQueryWrapper<Exam> qw = new LambdaQueryWrapper<Exam>().orderByDesc(Exam::getId);
        if ("TEACHER".equals(user.getRole())) {
            qw.eq(Exam::getCreatorId, user.getId());
        } else if ("STUDENT".equals(user.getRole())) {
            Long classId = classIdOf(user.getId());
            if (classId == null) {
                return List.of();
            }
            qw.eq(Exam::getClassId, classId).ge(Exam::getStatus, 1);
        }
        List<Exam> exams = examMapper.selectList(qw.last("limit 5"));
        Map<Long, String> classNames = classMapper.selectList(null).stream()
                .collect(Collectors.toMap(SysClass::getId, SysClass::getName, (a, b) -> a));
        Map<Long, String> paperTitles = paperMapper.selectList(null).stream()
                .collect(Collectors.toMap(Paper::getId, Paper::getTitle, (a, b) -> a));
        return exams.stream().map(e -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", e.getId());
            m.put("title", e.getTitle());
            m.put("paperTitle", paperTitles.get(e.getPaperId()));
            m.put("className", classNames.get(e.getClassId()));
            m.put("startTime", e.getStartTime());
            m.put("endTime", e.getEndTime());
            m.put("status", e.getStatus());
            m.put("statusName", statusName(e));
            return m;
        }).collect(Collectors.toList());
    }

    private String statusName(Exam e) {
        if (e.getStatus() == null) {
            return "草稿";
        }
        LocalDateTime now = LocalDateTime.now();
        if (e.getStatus() == 1) {
            if (e.getEndTime() != null && e.getEndTime().isBefore(now)) {
                return "已结束";
            }
            return e.getStartTime() != null && e.getStartTime().isBefore(now) ? "进行中" : "已发布";
        }
        return switch (e.getStatus()) {
            case 0 -> "草稿";
            case 3 -> "已结束";
            default -> "已发布";
        };
    }

    private List<Map<String, Object>> trend(LoginUser user) {
        List<Map<String, Object>> list = new ArrayList<>();
        if ("STUDENT".equals(user.getRole())) {
            List<ExamRecord> records = recordMapper.selectList(new LambdaQueryWrapper<ExamRecord>()
                    .eq(ExamRecord::getStudentId, user.getId())
                    .isNotNull(ExamRecord::getSubmitTime)
                    .orderByAsc(ExamRecord::getId).last("limit 8"));
            for (ExamRecord r : records) {
                Exam exam = examMapper.selectById(r.getExamId());
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("examTitle", exam == null ? "-" : exam.getTitle());
                m.put("avgScore", r.getTotalScore());
                list.add(m);
            }
            return list;
        }
        List<Exam> exams = examMapper.selectList(new LambdaQueryWrapper<Exam>()
                .in(Exam::getStatus, List.of(1, 2, 3))
                .orderByAsc(Exam::getId).last("limit 8"));
        for (Exam e : exams) {
            List<ExamRecord> records = recordMapper.selectList(new LambdaQueryWrapper<ExamRecord>()
                    .eq(ExamRecord::getExamId, e.getId())
                    .isNotNull(ExamRecord::getTotalScore));
            BigDecimal avg = records.isEmpty() ? BigDecimal.ZERO
                    : records.stream().map(ExamRecord::getTotalScore)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .divide(BigDecimal.valueOf(records.size()), 1, RoundingMode.HALF_UP);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("examTitle", e.getTitle());
            m.put("avgScore", avg);
            list.add(m);
        }
        return list;
    }

    private List<Map<String, Object>> todos(LoginUser user) {
        List<Map<String, Object>> todos = new ArrayList<>();
        if ("TEACHER".equals(user.getRole())) {
            long pending = pendingAnswers(user.getId());
            if (pending > 0) {
                todos.add(todo("有 " + pending + " 份主观题等待阅卷", "/grading"));
            }
            todos.add(todo("整理本学期题库，补充简答题", "/questions"));
        } else if ("ADMIN".equals(user.getRole())) {
            todos.add(todo("检查本周期新增账号的班级归属", "/users"));
            todos.add(todo("查看系统操作日志", "/logs"));
        } else {
            Long classId = classIdOf(user.getId());
            if (classId != null) {
                long unsubmitted = examMapper.selectCount(new LambdaQueryWrapper<Exam>()
                        .eq(Exam::getClassId, classId).eq(Exam::getStatus, 1)
                        .le(Exam::getStartTime, LocalDateTime.now())
                        .ge(Exam::getEndTime, LocalDateTime.now()));
                if (unsubmitted > 0) {
                    todos.add(todo("有 " + unsubmitted + " 场考试正在进行", "/my-exams"));
                }
            }
            todos.add(todo("复习失分知识点，查看成绩报告", "/my-scores"));
        }
        return todos;
    }

    private Map<String, Object> todo(String text, String route) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("text", text);
        m.put("route", route);
        return m;
    }

    private long pendingAnswers(Long teacherId) {
        List<Long> examIds = examMapper.selectList(new LambdaQueryWrapper<Exam>()
                        .eq(Exam::getCreatorId, teacherId)).stream()
                .map(Exam::getId).collect(Collectors.toList());
        if (examIds.isEmpty()) {
            return 0;
        }
        return answerMapper.selectCount(new LambdaQueryWrapper<AnswerRecord>()
                .in(AnswerRecord::getExamId, examIds)
                .isNull(AnswerRecord::getScore));
    }

    private Long classIdOf(Long studentId) {
        ClassStudent cs = classStudentMapper.selectOne(new LambdaQueryWrapper<ClassStudent>()
                .eq(ClassStudent::getStudentId, studentId).last("limit 1"));
        return cs == null ? null : cs.getClassId();
    }

    public List<UserVO> userNames() {
        return userMapper.selectList(null).stream()
                .sorted(Comparator.comparing(u -> u.getId()))
                .map(UserVO::from).collect(Collectors.toList());
    }
}
