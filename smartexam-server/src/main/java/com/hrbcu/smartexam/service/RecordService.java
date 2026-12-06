package com.hrbcu.smartexam.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.hrbcu.smartexam.common.BizException;
import com.hrbcu.smartexam.common.JsonUtil;
import com.hrbcu.smartexam.common.PageResult;
import com.hrbcu.smartexam.dto.ExamPaperVO;
import com.hrbcu.smartexam.dto.RecordReportVO;
import com.hrbcu.smartexam.dto.StartExamVO;
import com.hrbcu.smartexam.dto.SubmitResultVO;
import com.hrbcu.smartexam.entity.AnswerRecord;
import com.hrbcu.smartexam.entity.Exam;
import com.hrbcu.smartexam.entity.ExamRecord;
import com.hrbcu.smartexam.entity.KnowledgePoint;
import com.hrbcu.smartexam.entity.Paper;
import com.hrbcu.smartexam.entity.PaperQuestion;
import com.hrbcu.smartexam.entity.Question;
import com.hrbcu.smartexam.llm.LlmService;
import com.hrbcu.smartexam.mapper.AnswerRecordMapper;
import com.hrbcu.smartexam.mapper.ExamMapper;
import com.hrbcu.smartexam.mapper.ExamRecordMapper;
import com.hrbcu.smartexam.mapper.KnowledgePointMapper;
import com.hrbcu.smartexam.mapper.PaperMapper;
import com.hrbcu.smartexam.mapper.PaperQuestionMapper;
import com.hrbcu.smartexam.mapper.QuestionMapper;
import com.hrbcu.smartexam.security.SecurityUtils;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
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
 * 作答记录服务：断点续考、答案保存、交卷、我的成绩与成绩报告。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecordService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final BigDecimal SIXTY = BigDecimal.valueOf(60);
    private static final BigDecimal EIGHTY_FIVE = BigDecimal.valueOf(85);

    private final ExamRecordMapper examRecordMapper;
    private final ExamMapper examMapper;
    private final PaperMapper paperMapper;
    private final PaperQuestionMapper paperQuestionMapper;
    private final QuestionMapper questionMapper;
    private final AnswerRecordMapper answerRecordMapper;
    private final KnowledgePointMapper knowledgePointMapper;
    private final GradingService gradingService;
    private final ExamService examService;
    private final LlmService llmService;

    // ==================== 作答 ====================

    /** 读取作答页（断点续考）。 */
    public StartExamVO paper(Long recordId) {
        ExamRecord record = requireAccessible(recordId);
        return examService.buildPaperView(record);
    }

    /**
     * 批量保存答案。已超时则先完成自动交卷，再抛业务异常提示前端。
     */
    public Map<String, Object> save(Long recordId, List<ExamPaperVO.AnswerItem> answers) {
        ExamRecord record = requireStudentRecord(recordId);
        if (record.getStatus() == null || record.getStatus() != 0) {
            throw new BizException("试卷已提交，不能再保存答案");
        }
        Exam exam = examMapper.selectById(record.getExamId());
        if (exam == null) {
            throw new BizException("考试不存在");
        }
        LocalDateTime now = LocalDateTime.now();
        if (isTimeout(exam, record, now)) {
            doSubmit(record);
            throw new BizException("考试已结束，答案已自动提交");
        }
        Set<Long> validQuestionIds = paperQuestionIds(exam);
        Map<Long, AnswerRecord> existing = new HashMap<>();
        for (AnswerRecord answer : answerRecordMapper.selectList(new LambdaQueryWrapper<AnswerRecord>()
                .eq(AnswerRecord::getRecordId, recordId))) {
            existing.put(answer.getQuestionId(), answer);
        }
        if (answers != null) {
            for (ExamPaperVO.AnswerItem item : answers) {
                if (item == null || item.getQuestionId() == null) {
                    continue;
                }
                if (!validQuestionIds.isEmpty() && !validQuestionIds.contains(item.getQuestionId())) {
                    continue;
                }
                String content = item.getContent();
                AnswerRecord answer = existing.get(item.getQuestionId());
                if (answer == null) {
                    answer = new AnswerRecord();
                    answer.setRecordId(recordId);
                    answer.setExamId(exam.getId());
                    answer.setQuestionId(item.getQuestionId());
                    answer.setContent(content);
                    answer.setAutoScored(0);
                    answerRecordMapper.insert(answer);
                    existing.put(item.getQuestionId(), answer);
                } else if (!Objects.equals(answer.getContent(), content)) {
                    answerRecordMapper.update(null, new LambdaUpdateWrapper<AnswerRecord>()
                            .eq(AnswerRecord::getId, answer.getId())
                            .set(AnswerRecord::getContent, content));
                    answer.setContent(content);
                }
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("savedAt", now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        result.put("remainingSeconds", remainingSeconds(exam, record, now));
        return result;
    }

    /** 切屏上报，累计到 5 次时前端给出警告。 */
    public Map<String, Object> switchScreen(Long recordId) {
        ExamRecord record = requireStudentRecord(recordId);
        if (record.getStatus() == null || record.getStatus() != 0) {
            throw new BizException("试卷已提交，不能上报切屏");
        }
        int count = record.getSwitchCount() == null ? 0 : record.getSwitchCount();
        count++;
        record.setSwitchCount(count);
        examRecordMapper.updateById(record);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("switchCount", count);
        result.put("warn", count >= 5);
        return result;
    }

    /** 交卷：置为待阅卷，自动判客观题，无主观题时直接完成阅卷。 */
    public SubmitResultVO submit(Long recordId) {
        ExamRecord record = requireStudentRecord(recordId);
        if (record.getStatus() != null && record.getStatus() != 0) {
            throw new BizException("试卷已提交，请勿重复交卷");
        }
        return doSubmit(record);
    }

    private SubmitResultVO doSubmit(ExamRecord record) {
        LocalDateTime now = LocalDateTime.now();
        record.setStatus(1);
        record.setSubmitTime(now);
        if (record.getStartTime() != null) {
            record.setDurationSec((int) Math.max(0, Duration.between(record.getStartTime(), now).getSeconds()));
        }
        examRecordMapper.updateById(record);
        gradingService.gradeObjective(record.getId());
        ExamRecord fresh = examRecordMapper.selectById(record.getId());
        SubmitResultVO vo = new SubmitResultVO();
        vo.setTotalScore(scale(fresh.getTotalScore()));
        vo.setObjectiveScore(scale(fresh.getObjectiveScore()));
        vo.setSubjectiveScore(scale(fresh.getSubjectiveScore()));
        vo.setPendingReview(gradingService.pendingSubjective(record.getId()));
        return vo;
    }

    // ==================== 我的成绩 ====================

    /** 我的成绩分页。 */
    public PageResult<MyScoreItem> myScores(long page, long size) {
        Long studentId = SecurityUtils.currentId();
        Page<ExamRecord> result = examRecordMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<ExamRecord>()
                        .eq(ExamRecord::getStudentId, studentId)
                        .orderByDesc(ExamRecord::getId));
        List<ExamRecord> records = result.getRecords();
        if (records.isEmpty()) {
            return PageResult.of(List.of(), result.getTotal(), result.getCurrent(), result.getSize());
        }
        Map<Long, Exam> exams = new HashMap<>();
        for (Exam exam : examMapper.selectBatchIds(records.stream().map(ExamRecord::getExamId)
                .filter(Objects::nonNull).collect(Collectors.toSet()))) {
            exams.put(exam.getId(), exam);
        }
        Set<Long> paperIds = exams.values().stream().map(Exam::getPaperId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Paper> papers = new HashMap<>();
        if (!paperIds.isEmpty()) {
            for (Paper paper : paperMapper.selectBatchIds(paperIds)) {
                papers.put(paper.getId(), paper);
            }
        }
        List<MyScoreItem> list = new ArrayList<>(records.size());
        for (ExamRecord record : records) {
            Exam exam = exams.get(record.getExamId());
            if (exam == null) {
                continue;
            }
            Paper paper = exam.getPaperId() == null ? null : papers.get(exam.getPaperId());
            MyScoreItem item = new MyScoreItem();
            item.setRecordId(record.getId());
            item.setExamId(record.getExamId());
            item.setExamTitle(exam.getTitle());
            item.setScore(scale(record.getTotalScore()));
            item.setFullScore(paper == null ? null : paper.getTotalScore());
            item.setStatus(record.getStatus());
            item.setStatusName(ExamService.recordStatusName(record.getStatus()));
            item.setSubmitTime(record.getSubmitTime());
            if (record.getStatus() != null && (record.getStatus() == 1 || record.getStatus() == 2)) {
                BigDecimal score = record.getTotalScore() == null ? ZERO : record.getTotalScore();
                Long greater = examRecordMapper.selectCount(new LambdaQueryWrapper<ExamRecord>()
                        .eq(ExamRecord::getExamId, record.getExamId())
                        .in(ExamRecord::getStatus, 1, 2)
                        .gt(ExamRecord::getTotalScore, score));
                item.setRank(greater == null ? 1 : greater.intValue() + 1);
            }
            list.add(item);
        }
        return PageResult.of(list, result.getTotal(), result.getCurrent(), result.getSize());
    }

    // ==================== 成绩报告 ====================

    /** 成绩报告：试题回显、班级对比、知识点掌握度与学情建议。 */
    public RecordReportVO report(Long recordId) {
        ExamRecord record = requireStudentRecord(recordId);
        Exam exam = examMapper.selectById(record.getExamId());
        if (exam == null) {
            throw new BizException("考试不存在");
        }
        Paper paper = exam.getPaperId() == null ? null : paperMapper.selectById(exam.getPaperId());
        List<PaperQuestion> paperQuestions = paper == null ? List.of()
                : paperQuestionMapper.selectList(new LambdaQueryWrapper<PaperQuestion>()
                .eq(PaperQuestion::getPaperId, paper.getId())
                .orderByAsc(PaperQuestion::getSort));
        Map<Long, Question> questions = questions(paperQuestions.stream()
                .map(PaperQuestion::getQuestionId).toList());
        Map<Long, AnswerRecord> answerMap = answerRecordMapper.selectList(new LambdaQueryWrapper<AnswerRecord>()
                        .eq(AnswerRecord::getRecordId, recordId)).stream()
                .collect(Collectors.toMap(AnswerRecord::getQuestionId, a -> a, (a, b) -> a));

        BigDecimal score = scale(record.getTotalScore());
        BigDecimal fullScore = paper == null || paper.getTotalScore() == null ? ZERO : paper.getTotalScore();
        List<RecordReportVO.AnswerItem> answers = new ArrayList<>(paperQuestions.size());
        Map<Long, BigDecimal[]> kpAgg = new LinkedHashMap<>();
        Set<Long> kpIds = new HashSet<>();
        for (PaperQuestion paperQuestion : paperQuestions) {
            Question question = questions.get(paperQuestion.getQuestionId());
            if (question == null) {
                continue;
            }
            AnswerRecord answer = answerMap.get(question.getId());
            RecordReportVO.AnswerItem item = new RecordReportVO.AnswerItem();
            item.setQuestionId(question.getId());
            item.setType(question.getType());
            item.setTypeName(ExamService.typeName(question.getType()));
            item.setStem(question.getStem());
            item.setOptions(JsonUtil.toOptionList(question.getOptions()));
            item.setStandardAnswer(question.getAnswer());
            item.setAnalysis(question.getAnalysis());
            item.setContent(answer == null ? null : answer.getContent());
            item.setScore(answer == null || answer.getScore() == null ? null : scale(answer.getScore()));
            item.setFullScore(paperQuestion.getScore());
            item.setComment(answer == null ? null : answer.getComment());
            answers.add(item);
            if (question.getKpId() != null) {
                kpIds.add(question.getKpId());
                BigDecimal earned = answer == null || answer.getScore() == null ? ZERO : answer.getScore();
                BigDecimal total = paperQuestion.getScore() == null ? ZERO : paperQuestion.getScore();
                BigDecimal[] agg = kpAgg.computeIfAbsent(question.getKpId(), k -> new BigDecimal[]{ZERO, ZERO});
                agg[0] = agg[0].add(earned);
                agg[1] = agg[1].add(total);
            }
        }

        Map<Long, KnowledgePoint> knowledgePoints = new HashMap<>();
        if (!kpIds.isEmpty()) {
            for (KnowledgePoint kp : knowledgePointMapper.selectBatchIds(kpIds)) {
                knowledgePoints.put(kp.getId(), kp);
            }
        }
        List<RecordReportVO.KpMastery> mastery = new ArrayList<>(kpAgg.size());
        for (Map.Entry<Long, BigDecimal[]> entry : kpAgg.entrySet()) {
            KnowledgePoint kp = knowledgePoints.get(entry.getKey());
            BigDecimal earned = entry.getValue()[0];
            BigDecimal total = entry.getValue()[1];
            RecordReportVO.KpMastery item = new RecordReportVO.KpMastery();
            item.setKpName(kp == null ? "未归类" : kp.getName());
            item.setScore(scale(earned));
            item.setFullScore(scale(total));
            item.setRate(percent(earned, total));
            mastery.add(item);
        }

        List<ExamRecord> classRecords = examRecordMapper.selectList(new LambdaQueryWrapper<ExamRecord>()
                .eq(ExamRecord::getExamId, record.getExamId())
                .in(ExamRecord::getStatus, 1, 2));
        BigDecimal classAvg = ZERO;
        BigDecimal classMax = ZERO;
        BigDecimal sum = ZERO;
        for (ExamRecord classRecord : classRecords) {
            BigDecimal value = classRecord.getTotalScore() == null ? ZERO : classRecord.getTotalScore();
            sum = sum.add(value);
            if (value.compareTo(classMax) > 0) {
                classMax = value;
            }
        }
        if (!classRecords.isEmpty()) {
            classAvg = sum.divide(BigDecimal.valueOf(classRecords.size()), 1, RoundingMode.HALF_UP);
        }
        int rank = 1;
        for (ExamRecord classRecord : classRecords) {
            BigDecimal value = classRecord.getTotalScore() == null ? ZERO : classRecord.getTotalScore();
            if (value.compareTo(score) > 0) {
                rank++;
            }
        }
        int total = classRecords.size();
        // 未交卷（超时/作答中）记录不参与排名，避免出现 16/15 这类越界名次
        if (total > 0 && rank > total) {
            rank = total;
        }

        RecordReportVO.Summary summary = new RecordReportVO.Summary();
        summary.setScore(score);
        summary.setFullScore(scale(fullScore));
        summary.setClassAvg(classAvg);
        summary.setClassMax(scale(classMax));
        summary.setRank(rank);
        summary.setTotal(total);
        summary.setCorrectRate(percent(score, fullScore));
        summary.setKpMastery(mastery);
        summary.setAdvice(buildAdvice(exam, score, fullScore, mastery, rank, total));

        RecordReportVO vo = new RecordReportVO();
        vo.setRecord(recordInfo(record));
        vo.setExam(examInfo(exam, paper));
        vo.setPaper(paperInfo(paper));
        vo.setAnswers(answers);
        vo.setSummary(summary);
        return vo;
    }

    // ==================== 内部工具 ====================

    private String buildAdvice(Exam exam, BigDecimal score, BigDecimal fullScore,
                               List<RecordReportVO.KpMastery> mastery, int rank, int total) {
        String weak = mastery.stream()
                .filter(m -> m.getRate() != null && m.getRate().compareTo(SIXTY) < 0)
                .sorted(Comparator.comparing(RecordReportVO.KpMastery::getRate))
                .limit(3)
                .map(RecordReportVO.KpMastery::getKpName)
                .collect(Collectors.joining("、"));
        String strong = mastery.stream()
                .filter(m -> m.getRate() != null && m.getRate().compareTo(EIGHTY_FIVE) >= 0)
                .sorted(Comparator.comparing(RecordReportVO.KpMastery::getRate).reversed())
                .limit(3)
                .map(RecordReportVO.KpMastery::getKpName)
                .collect(Collectors.joining("、"));
        if (strong.isBlank() && !mastery.isEmpty()) {
            strong = mastery.stream()
                    .max(Comparator.comparing(RecordReportVO.KpMastery::getRate))
                    .map(RecordReportVO.KpMastery::getKpName).orElse("");
        }
        try {
            return llmService.advice(SecurityUtils.current().getName(), exam.getTitle(),
                    score.doubleValue(), fullScore.doubleValue(), weak, strong, rank, total,
                    SecurityUtils.currentId());
        } catch (Exception e) {
            log.warn("生成学情建议失败：{}", e.getMessage());
            return "本次得分 " + score + "/" + fullScore + "，班级排名 " + rank + "/" + total
                    + "。建议先针对薄弱知识点重做一遍错题，再对照解析逐条核对要点。";
        }
    }

    private ExamRecord requireStudentRecord(Long recordId) {
        ExamRecord record = examRecordMapper.selectById(recordId);
        if (record == null) {
            throw new BizException("考试记录不存在");
        }
        if (!Objects.equals(record.getStudentId(), SecurityUtils.currentId())) {
            throw new BizException(403, "无权操作该考试记录");
        }
        return record;
    }

    /** 学生只能查看本人记录，教师可查看本场考试的作答页。 */
    private ExamRecord requireAccessible(Long recordId) {
        ExamRecord record = examRecordMapper.selectById(recordId);
        if (record == null) {
            throw new BizException("考试记录不存在");
        }
        if (SecurityUtils.isStudent() && !Objects.equals(record.getStudentId(), SecurityUtils.currentId())) {
            throw new BizException(403, "无权访问该考试记录");
        }
        return record;
    }

    private Set<Long> paperQuestionIds(Exam exam) {
        if (exam.getPaperId() == null) {
            return Set.of();
        }
        return paperQuestionMapper.selectList(new LambdaQueryWrapper<PaperQuestion>()
                        .eq(PaperQuestion::getPaperId, exam.getPaperId())).stream()
                .map(PaperQuestion::getQuestionId).collect(Collectors.toSet());
    }

    private boolean isTimeout(Exam exam, ExamRecord record, LocalDateTime now) {
        if (exam.getStatus() != null && exam.getStatus() == 3) {
            return true;
        }
        if (exam.getEndTime() != null && now.isAfter(exam.getEndTime())) {
            return true;
        }
        return exam.getDuration() != null && exam.getDuration() > 0 && record.getStartTime() != null
                && now.isAfter(record.getStartTime().plusMinutes(exam.getDuration()));
    }

    private Integer remainingSeconds(Exam exam, ExamRecord record, LocalDateTime now) {
        long remain = Long.MAX_VALUE;
        if (exam.getEndTime() != null) {
            remain = Duration.between(now, exam.getEndTime()).getSeconds();
        }
        if (exam.getDuration() != null && exam.getDuration() > 0 && record.getStartTime() != null) {
            long left = exam.getDuration() * 60L - Duration.between(record.getStartTime(), now).getSeconds();
            remain = Math.min(remain, left);
        }
        if (remain == Long.MAX_VALUE) {
            remain = 0;
        }
        return (int) Math.max(0, Math.min(remain, Integer.MAX_VALUE));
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

    private RecordReportVO.RecordInfo recordInfo(ExamRecord record) {
        RecordReportVO.RecordInfo info = new RecordReportVO.RecordInfo();
        info.setRecordId(record.getId());
        info.setExamId(record.getExamId());
        info.setStudentId(record.getStudentId());
        info.setStatus(record.getStatus());
        info.setStatusName(ExamService.recordStatusName(record.getStatus()));
        info.setStartTime(record.getStartTime());
        info.setSubmitTime(record.getSubmitTime());
        info.setDurationSec(record.getDurationSec());
        info.setSwitchCount(record.getSwitchCount());
        info.setObjectiveScore(scale(record.getObjectiveScore()));
        info.setSubjectiveScore(scale(record.getSubjectiveScore()));
        info.setTotalScore(scale(record.getTotalScore()));
        return info;
    }

    private RecordReportVO.ExamInfo examInfo(Exam exam, Paper paper) {
        RecordReportVO.ExamInfo info = new RecordReportVO.ExamInfo();
        info.setId(exam.getId());
        info.setTitle(exam.getTitle());
        info.setPaperId(exam.getPaperId());
        info.setPaperTitle(paper == null ? null : paper.getTitle());
        info.setStartTime(exam.getStartTime());
        info.setEndTime(exam.getEndTime());
        info.setDuration(exam.getDuration());
        info.setStatus(exam.getStatus());
        info.setStatusName(ExamService.examStatusName(ExamService.effectiveStatus(exam)));
        return info;
    }

    private RecordReportVO.PaperInfo paperInfo(Paper paper) {
        if (paper == null) {
            return null;
        }
        RecordReportVO.PaperInfo info = new RecordReportVO.PaperInfo();
        info.setId(paper.getId());
        info.setTitle(paper.getTitle());
        info.setTotalScore(paper.getTotalScore());
        info.setDuration(paper.getDuration());
        info.setQuestionCount(paper.getQuestionCount());
        return info;
    }

    private BigDecimal percent(BigDecimal part, BigDecimal total) {
        if (total == null || total.compareTo(ZERO) == 0) {
            return ZERO;
        }
        BigDecimal value = part == null ? ZERO : part;
        return value.multiply(BigDecimal.valueOf(100)).divide(total, 1, RoundingMode.HALF_UP);
    }

    private BigDecimal scale(BigDecimal value) {
        return (value == null ? ZERO : value).setScale(1, RoundingMode.HALF_UP);
    }

    /** 我的成绩列表项。 */
    @Data
    public static class MyScoreItem {

        private Long recordId;

        private Long examId;

        private String examTitle;

        private BigDecimal score;

        private BigDecimal fullScore;

        private Integer status;

        private String statusName;

        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime submitTime;

        /** 未交卷时为空 */
        private Integer rank;
    }
}
