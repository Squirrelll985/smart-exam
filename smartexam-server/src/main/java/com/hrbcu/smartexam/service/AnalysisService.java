package com.hrbcu.smartexam.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.hrbcu.smartexam.common.BizException;
import com.hrbcu.smartexam.dto.ExamAnalysisVO;
import com.hrbcu.smartexam.entity.AnswerRecord;
import com.hrbcu.smartexam.entity.ClassStudent;
import com.hrbcu.smartexam.entity.Exam;
import com.hrbcu.smartexam.entity.ExamRecord;
import com.hrbcu.smartexam.entity.KnowledgePoint;
import com.hrbcu.smartexam.entity.Paper;
import com.hrbcu.smartexam.entity.PaperQuestion;
import com.hrbcu.smartexam.entity.Question;
import com.hrbcu.smartexam.entity.SysClass;
import com.hrbcu.smartexam.entity.SysUser;
import com.hrbcu.smartexam.mapper.AnswerRecordMapper;
import com.hrbcu.smartexam.mapper.ClassStudentMapper;
import com.hrbcu.smartexam.mapper.ExamMapper;
import com.hrbcu.smartexam.mapper.ExamRecordMapper;
import com.hrbcu.smartexam.mapper.KnowledgePointMapper;
import com.hrbcu.smartexam.mapper.PaperMapper;
import com.hrbcu.smartexam.mapper.PaperQuestionMapper;
import com.hrbcu.smartexam.mapper.QuestionMapper;
import com.hrbcu.smartexam.mapper.SysClassMapper;
import com.hrbcu.smartexam.mapper.SysUserMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 统计分析服务：单场考试分析、班级统计与历次考试趋势。
 * 所有 rate 类字段均为 0~100 的百分数。
 */
@Service
@RequiredArgsConstructor
public class AnalysisService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final BigDecimal SIXTY = BigDecimal.valueOf(60);
    private static final BigDecimal EIGHTY_FIVE = BigDecimal.valueOf(85);

    private final ExamMapper examMapper;
    private final ExamRecordMapper examRecordMapper;
    private final AnswerRecordMapper answerRecordMapper;
    private final PaperMapper paperMapper;
    private final PaperQuestionMapper paperQuestionMapper;
    private final QuestionMapper questionMapper;
    private final KnowledgePointMapper knowledgePointMapper;
    private final SysClassMapper sysClassMapper;
    private final ClassStudentMapper classStudentMapper;
    private final SysUserMapper sysUserMapper;
    private final ExamService examService;

    /** 单场考试分析。 */
    public ExamAnalysisVO analyze(Long examId) {
        Exam exam = examMapper.selectById(examId);
        if (exam == null) {
            throw new BizException("考试不存在");
        }
        Paper paper = exam.getPaperId() == null ? null : paperMapper.selectById(exam.getPaperId());
        BigDecimal fullScore = paper == null || paper.getTotalScore() == null ? ZERO : paper.getTotalScore();
        List<PaperQuestion> paperQuestions = paper == null ? List.of()
                : paperQuestionMapper.selectList(new LambdaQueryWrapper<PaperQuestion>()
                .eq(PaperQuestion::getPaperId, paper.getId())
                .orderByAsc(PaperQuestion::getSort));
        Map<Long, Question> questions = questions(paperQuestions.stream()
                .map(PaperQuestion::getQuestionId).toList());

        List<ExamRecord> records = examRecordMapper.selectList(new LambdaQueryWrapper<ExamRecord>()
                .eq(ExamRecord::getExamId, examId)
                .in(ExamRecord::getStatus, 1, 2));
        Map<Long, Map<Long, BigDecimal>> answerScores = loadAnswerScores(records.stream()
                .map(ExamRecord::getId).toList());

        // 汇总分数
        BigDecimal sum = ZERO;
        BigDecimal max = ZERO;
        BigDecimal min = null;
        int pass = 0;
        int excellent = 0;
        int[] buckets = new int[5];
        for (ExamRecord record : records) {
            BigDecimal score = record.getTotalScore() == null ? ZERO : record.getTotalScore();
            sum = sum.add(score);
            if (score.compareTo(max) > 0) {
                max = score;
            }
            if (min == null || score.compareTo(min) < 0) {
                min = score;
            }
            BigDecimal rate = percent(score, fullScore);
            if (rate.compareTo(SIXTY) >= 0) {
                pass++;
            }
            if (rate.compareTo(EIGHTY_FIVE) >= 0) {
                excellent++;
            }
            buckets[bucket(rate)]++;
        }
        int submitted = records.size();

        ExamAnalysisVO.Summary summary = new ExamAnalysisVO.Summary();
        summary.setParticipants(participants(exam));
        summary.setSubmitted(submitted);
        summary.setAvgScore(submitted == 0 ? ZERO : sum.divide(BigDecimal.valueOf(submitted), 1, RoundingMode.HALF_UP));
        summary.setMaxScore(scale(max));
        summary.setMinScore(scale(min == null ? ZERO : min));
        summary.setPassRate(percent(BigDecimal.valueOf(pass), BigDecimal.valueOf(submitted)));
        summary.setExcellentRate(percent(BigDecimal.valueOf(excellent), BigDecimal.valueOf(submitted)));

        String[] ranges = {"0-59", "60-69", "70-79", "80-89", "90-100"};
        List<ExamAnalysisVO.DistributionItem> distribution = new ArrayList<>(5);
        for (int i = 0; i < ranges.length; i++) {
            ExamAnalysisVO.DistributionItem item = new ExamAnalysisVO.DistributionItem();
            item.setRange(ranges[i]);
            item.setCount(buckets[i]);
            distribution.add(item);
        }

        // 高分组 / 低分组（各取 27%）
        List<ExamRecord> ranked = new ArrayList<>(records);
        ranked.sort(Comparator.comparing((ExamRecord r) -> r.getTotalScore() == null ? ZERO : r.getTotalScore())
                .reversed());
        int groupSize = ranked.isEmpty() ? 0 : Math.max(1, (int) Math.ceil(ranked.size() * 0.27));
        List<ExamRecord> highGroup = groupSize == 0 ? List.of()
                : ranked.subList(0, Math.min(groupSize, ranked.size()));
        List<ExamRecord> lowGroup = groupSize == 0 ? List.of()
                : ranked.subList(Math.max(0, ranked.size() - groupSize), ranked.size());

        List<ExamAnalysisVO.QuestionStat> questionStats = new ArrayList<>(paperQuestions.size());
        for (PaperQuestion paperQuestion : paperQuestions) {
            Question question = questions.get(paperQuestion.getQuestionId());
            if (question == null) {
                continue;
            }
            BigDecimal questionScore = paperQuestion.getScore() == null ? ZERO : paperQuestion.getScore();
            double avgRate = records.isEmpty() ? 0
                    : records.stream().mapToDouble(r -> rateOf(answerScores, r.getId(), question.getId(), questionScore))
                    .average().orElse(0);
            double highRate = groupRate(highGroup, answerScores, question.getId(), questionScore);
            double lowRate = groupRate(lowGroup, answerScores, question.getId(), questionScore);
            ExamAnalysisVO.QuestionStat stat = new ExamAnalysisVO.QuestionStat();
            stat.setQuestionId(question.getId());
            stat.setStem(question.getStem());
            stat.setType(question.getType());
            stat.setAvgRate(ratio(avgRate));
            stat.setDifficultyIndex(ratio(avgRate));
            stat.setDiscrimination(ratio(highRate - lowRate));
            questionStats.add(stat);
        }

        // 知识点掌握度
        Map<Long, BigDecimal[]> kpAgg = new LinkedHashMap<>();
        Set<Long> kpIds = new HashSet<>();
        for (PaperQuestion paperQuestion : paperQuestions) {
            Question question = questions.get(paperQuestion.getQuestionId());
            if (question == null) {
                continue;
            }
            BigDecimal questionScore = paperQuestion.getScore() == null ? ZERO : paperQuestion.getScore();
            Long key = question.getKpId() == null ? 0L : question.getKpId();
            if (question.getKpId() != null) {
                kpIds.add(question.getKpId());
            }
            BigDecimal[] agg = kpAgg.computeIfAbsent(key, k -> new BigDecimal[]{ZERO, ZERO});
            for (ExamRecord record : records) {
                BigDecimal earned = answerScores.getOrDefault(record.getId(), Map.of()).get(question.getId());
                agg[0] = agg[0].add(earned == null ? ZERO : earned);
                agg[1] = agg[1].add(questionScore);
            }
        }
        Map<Long, KnowledgePoint> knowledgePoints = new HashMap<>();
        if (!kpIds.isEmpty()) {
            for (KnowledgePoint kp : knowledgePointMapper.selectBatchIds(kpIds)) {
                knowledgePoints.put(kp.getId(), kp);
            }
        }
        List<ExamAnalysisVO.KpStat> kpStats = new ArrayList<>(kpAgg.size());
        for (Map.Entry<Long, BigDecimal[]> entry : kpAgg.entrySet()) {
            ExamAnalysisVO.KpStat stat = new ExamAnalysisVO.KpStat();
            KnowledgePoint kp = knowledgePoints.get(entry.getKey());
            stat.setKpName(kp == null ? "未归类" : kp.getName());
            stat.setAvgRate(percent(entry.getValue()[0], entry.getValue()[1]));
            kpStats.add(stat);
        }

        // 成绩排名
        Map<Long, SysUser> userMap = users(ranked.stream().map(ExamRecord::getStudentId).toList());
        List<ExamAnalysisVO.ScoreItem> scoreList = new ArrayList<>(ranked.size());
        int rank = 0;
        for (ExamRecord record : ranked) {
            rank++;
            SysUser student = userMap.get(record.getStudentId());
            ExamAnalysisVO.ScoreItem item = new ExamAnalysisVO.ScoreItem();
            item.setStudentName(student == null ? null : student.getRealName());
            item.setScore(scale(record.getTotalScore()));
            item.setRank(rank);
            scoreList.add(item);
        }

        ExamAnalysisVO vo = new ExamAnalysisVO();
        vo.setExam(examService.detail(examId));
        vo.setSummary(summary);
        vo.setDistribution(distribution);
        vo.setQuestionStats(questionStats);
        vo.setKpStats(kpStats);
        vo.setScoreList(scoreList);
        return vo;
    }

    /** 班级列表统计。 */
    public List<ClassStat> classStats() {
        List<SysClass> classes = sysClassMapper.selectList(null);
        if (classes.isEmpty()) {
            return List.of();
        }
        List<Exam> exams = examMapper.selectList(new LambdaQueryWrapper<Exam>()
                .ge(Exam::getStatus, 1)
                .orderByAsc(Exam::getId));
        Map<Long, List<Exam>> examsByClass = exams.stream()
                .filter(e -> e.getClassId() != null)
                .collect(Collectors.groupingBy(Exam::getClassId));
        Map<Long, List<ExamRecord>> recordsByExam = new HashMap<>();
        if (!exams.isEmpty()) {
            for (ExamRecord record : examRecordMapper.selectList(new LambdaQueryWrapper<ExamRecord>()
                    .in(ExamRecord::getExamId, exams.stream().map(Exam::getId).toList())
                    .in(ExamRecord::getStatus, 1, 2))) {
                recordsByExam.computeIfAbsent(record.getExamId(), k -> new ArrayList<>()).add(record);
            }
        }
        Map<Long, Integer> studentCounts = new HashMap<>();
        for (ClassStudent relation : classStudentMapper.selectList(null)) {
            studentCounts.merge(relation.getClassId(), 1, Integer::sum);
        }
        List<ClassStat> list = new ArrayList<>(classes.size());
        for (SysClass clazz : classes) {
            List<Exam> classExams = examsByClass.getOrDefault(clazz.getId(), List.of());
            BigDecimal total = ZERO;
            int count = 0;
            for (Exam exam : classExams) {
                for (ExamRecord record : recordsByExam.getOrDefault(exam.getId(), List.of())) {
                    total = total.add(record.getTotalScore() == null ? ZERO : record.getTotalScore());
                    count++;
                }
            }
            ClassStat stat = new ClassStat();
            stat.setClassId(clazz.getId());
            stat.setClassName(clazz.getName());
            stat.setExamCount(classExams.size());
            stat.setAvgScore(count == 0 ? ZERO : total.divide(BigDecimal.valueOf(count), 1, RoundingMode.HALF_UP));
            stat.setStudentCount(studentCounts.getOrDefault(clazz.getId(), 0));
            list.add(stat);
        }
        return list;
    }

    /** 班级历次考试平均分趋势。 */
    public List<TrendPoint> trend(Long classId) {
        List<Exam> exams = examMapper.selectList(new LambdaQueryWrapper<Exam>()
                .eq(Exam::getClassId, classId)
                .ge(Exam::getStatus, 1)
                .orderByAsc(Exam::getStartTime)
                .orderByAsc(Exam::getId));
        if (exams.isEmpty()) {
            return List.of();
        }
        List<ExamRecord> records = examRecordMapper.selectList(new LambdaQueryWrapper<ExamRecord>()
                .in(ExamRecord::getExamId, exams.stream().map(Exam::getId).toList())
                .in(ExamRecord::getStatus, 1, 2));
        Map<Long, List<ExamRecord>> byExam = records.stream()
                .collect(Collectors.groupingBy(ExamRecord::getExamId));
        List<TrendPoint> list = new ArrayList<>(exams.size());
        for (Exam exam : exams) {
            List<ExamRecord> examRecords = byExam.getOrDefault(exam.getId(), List.of());
            BigDecimal total = ZERO;
            for (ExamRecord record : examRecords) {
                total = total.add(record.getTotalScore() == null ? ZERO : record.getTotalScore());
            }
            TrendPoint point = new TrendPoint();
            point.setExamTitle(exam.getTitle());
            point.setExamDate(exam.getStartTime() == null ? null : exam.getStartTime().toLocalDate());
            point.setAvgScore(examRecords.isEmpty() ? ZERO
                    : total.divide(BigDecimal.valueOf(examRecords.size()), 1, RoundingMode.HALF_UP));
            list.add(point);
        }
        return list;
    }

    // ==================== 内部工具 ====================

    private Map<Long, Map<Long, BigDecimal>> loadAnswerScores(List<Long> recordIds) {
        Map<Long, Map<Long, BigDecimal>> result = new HashMap<>();
        if (recordIds.isEmpty()) {
            return result;
        }
        for (AnswerRecord answer : answerRecordMapper.selectList(new LambdaQueryWrapper<AnswerRecord>()
                .in(AnswerRecord::getRecordId, recordIds))) {
            result.computeIfAbsent(answer.getRecordId(), k -> new HashMap<>())
                    .put(answer.getQuestionId(), answer.getScore());
        }
        return result;
    }

    private double groupRate(List<ExamRecord> group, Map<Long, Map<Long, BigDecimal>> answerScores,
                             Long questionId, BigDecimal fullScore) {
        if (group.isEmpty()) {
            return 0;
        }
        double sum = 0;
        for (ExamRecord record : group) {
            sum += rateOf(answerScores, record.getId(), questionId, fullScore);
        }
        return sum / group.size();
    }

    private double rateOf(Map<Long, Map<Long, BigDecimal>> answerScores, Long recordId,
                          Long questionId, BigDecimal fullScore) {
        if (fullScore == null || fullScore.compareTo(ZERO) <= 0) {
            return 0;
        }
        BigDecimal score = answerScores.getOrDefault(recordId, Map.of()).get(questionId);
        double value = score == null ? 0 : score.doubleValue();
        return value * 100 / fullScore.doubleValue();
    }

    private int bucket(BigDecimal rate) {
        double value = rate == null ? 0 : rate.doubleValue();
        if (value >= 90) {
            return 4;
        }
        if (value >= 80) {
            return 3;
        }
        if (value >= 70) {
            return 2;
        }
        if (value >= 60) {
            return 1;
        }
        return 0;
    }

    private int participants(Exam exam) {
        if (exam.getClassId() == null) {
            return 0;
        }
        Long count = classStudentMapper.selectCount(new LambdaQueryWrapper<ClassStudent>()
                .eq(ClassStudent::getClassId, exam.getClassId()));
        return count == null ? 0 : count.intValue();
    }

    private Map<Long, Question> questions(List<Long> ids) {
        Set<Long> distinct = ids == null ? Set.of()
                : ids.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (distinct.isEmpty()) {
            return Map.of();
        }
        return questionMapper.selectBatchIds(distinct).stream()
                .collect(Collectors.toMap(Question::getId, q -> q, (a, b) -> a));
    }

    private Map<Long, SysUser> users(List<Long> ids) {
        Set<Long> distinct = ids == null ? Set.of()
                : ids.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (distinct.isEmpty()) {
            return Map.of();
        }
        return sysUserMapper.selectBatchIds(distinct).stream()
                .collect(Collectors.toMap(SysUser::getId, u -> u, (a, b) -> a));
    }

    private BigDecimal percent(BigDecimal part, BigDecimal total) {
        if (total == null || total.compareTo(ZERO) == 0) {
            return ZERO;
        }
        BigDecimal value = part == null ? ZERO : part;
        return value.multiply(BigDecimal.valueOf(100)).divide(total, 1, RoundingMode.HALF_UP);
    }

    private BigDecimal ratio(double value) {
        return BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP);
    }

    private BigDecimal scale(BigDecimal value) {
        return (value == null ? ZERO : value).setScale(1, RoundingMode.HALF_UP);
    }

    /** 班级维度统计项。 */
    @Data
    public static class ClassStat {

        private Long classId;

        private String className;

        private Integer examCount;

        private BigDecimal avgScore;

        private Integer studentCount;
    }

    /** 考试趋势点。 */
    @Data
    public static class TrendPoint {

        private String examTitle;

        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate examDate;

        private BigDecimal avgScore;
    }
}
