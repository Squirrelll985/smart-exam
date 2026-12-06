package com.hrbcu.smartexam.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.hrbcu.smartexam.common.BizException;
import com.hrbcu.smartexam.common.JsonUtil;
import com.hrbcu.smartexam.common.PageResult;
import com.hrbcu.smartexam.dto.ExamForm;
import com.hrbcu.smartexam.dto.ExamPaperVO;
import com.hrbcu.smartexam.dto.ExamVO;
import com.hrbcu.smartexam.dto.StartExamVO;
import com.hrbcu.smartexam.dto.StudentExamVO;
import com.hrbcu.smartexam.entity.AnswerRecord;
import com.hrbcu.smartexam.entity.ClassStudent;
import com.hrbcu.smartexam.entity.Exam;
import com.hrbcu.smartexam.entity.ExamRecord;
import com.hrbcu.smartexam.entity.Paper;
import com.hrbcu.smartexam.entity.PaperQuestion;
import com.hrbcu.smartexam.entity.Question;
import com.hrbcu.smartexam.entity.SysClass;
import com.hrbcu.smartexam.entity.SysUser;
import com.hrbcu.smartexam.mapper.AnswerRecordMapper;
import com.hrbcu.smartexam.mapper.ClassStudentMapper;
import com.hrbcu.smartexam.mapper.ExamMapper;
import com.hrbcu.smartexam.mapper.ExamRecordMapper;
import com.hrbcu.smartexam.mapper.PaperMapper;
import com.hrbcu.smartexam.mapper.PaperQuestionMapper;
import com.hrbcu.smartexam.mapper.QuestionMapper;
import com.hrbcu.smartexam.mapper.SysClassMapper;
import com.hrbcu.smartexam.mapper.SysUserMapper;
import com.hrbcu.smartexam.security.SecurityUtils;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 考试服务：教师端考试维护、发布、结束，学生端考试列表与开考。
 */
@Service
@RequiredArgsConstructor
public class ExamService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final int STATUS_DRAFT = 0;
    private static final int STATUS_PUBLISHED = 1;
    private static final int STATUS_FINISHED = 3;

    private final ExamMapper examMapper;
    private final ExamRecordMapper examRecordMapper;
    private final PaperMapper paperMapper;
    private final PaperQuestionMapper paperQuestionMapper;
    private final QuestionMapper questionMapper;
    private final AnswerRecordMapper answerRecordMapper;
    private final SysClassMapper sysClassMapper;
    private final ClassStudentMapper classStudentMapper;
    private final SysUserMapper sysUserMapper;
    private final GradingService gradingService;

    // ==================== 教师端考试管理 ====================

    /** 考试分页，状态按当前时间动态折算。 */
    public PageResult<ExamVO> page(Long classId, Integer status, String keyword, long page, long size) {
        LambdaQueryWrapper<Exam> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(classId != null, Exam::getClassId, classId);
        applyStatusFilter(wrapper, status);
        wrapper.like(keyword != null && !keyword.isBlank(), Exam::getTitle, keyword);
        wrapper.orderByDesc(Exam::getCreatedAt).orderByDesc(Exam::getId);
        Page<Exam> result = examMapper.selectPage(new Page<>(page, size), wrapper);
        List<ExamVO> list = fill(result.getRecords());
        return PageResult.of(list, result.getTotal(), result.getCurrent(), result.getSize());
    }

    /** 考试详情。 */
    public ExamVO detail(Long id) {
        Exam exam = examMapper.selectById(id);
        if (exam == null) {
            throw new BizException("考试不存在");
        }
        return fill(List.of(exam)).get(0);
    }

    /** 新增考试，默认草稿状态。 */
    public void create(ExamForm form) {
        validateForm(form);
        Paper paper = paperMapper.selectById(form.getPaperId());
        if (paper == null) {
            throw new BizException("试卷不存在");
        }
        if (sysClassMapper.selectById(form.getClassId()) == null) {
            throw new BizException("班级不存在");
        }
        Exam exam = new Exam();
        fillExam(exam, form);
        exam.setStatus(STATUS_DRAFT);
        exam.setCreatorId(SecurityUtils.currentId());
        exam.setCreatedAt(LocalDateTime.now());
        examMapper.insert(exam);
    }

    /** 修改考试，已结束或已有作答时限制关键字段变更。 */
    public void update(Long id, ExamForm form) {
        Exam exam = examMapper.selectById(id);
        if (exam == null) {
            throw new BizException("考试不存在");
        }
        if (exam.getStatus() != null && exam.getStatus() == STATUS_FINISHED) {
            throw new BizException("已结束的考试不能修改");
        }
        validateForm(form);
        if (paperMapper.selectById(form.getPaperId()) == null) {
            throw new BizException("试卷不存在");
        }
        if (sysClassMapper.selectById(form.getClassId()) == null) {
            throw new BizException("班级不存在");
        }
        Long recordCount = examRecordMapper.selectCount(new LambdaQueryWrapper<ExamRecord>()
                .eq(ExamRecord::getExamId, id));
        if (recordCount != null && recordCount > 0
                && (!Objects.equals(exam.getPaperId(), form.getPaperId())
                || !Objects.equals(exam.getClassId(), form.getClassId()))) {
            throw new BizException("该考试已有学生作答，不能更换试卷或班级");
        }
        fillExam(exam, form);
        examMapper.updateById(exam);
    }

    /** 删除考试，已有作答记录时禁止删除。 */
    public void delete(Long id) {
        Exam exam = examMapper.selectById(id);
        if (exam == null) {
            throw new BizException("考试不存在");
        }
        Long recordCount = examRecordMapper.selectCount(new LambdaQueryWrapper<ExamRecord>()
                .eq(ExamRecord::getExamId, id));
        if (recordCount != null && recordCount > 0) {
            throw new BizException("该考试已有作答记录，不能删除");
        }
        examMapper.deleteById(id);
    }

    /** 发布考试：草稿 -> 已发布。 */
    public void publish(Long id) {
        Exam exam = examMapper.selectById(id);
        if (exam == null) {
            throw new BizException("考试不存在");
        }
        if (exam.getStatus() == null || exam.getStatus() != STATUS_DRAFT) {
            throw new BizException("只有草稿状态的考试可以发布");
        }
        exam.setStatus(STATUS_PUBLISHED);
        examMapper.updateById(exam);
    }

    /**
     * 结束考试：考试置为已结束，作答中的记录置为超时未交，
     * 并对已交卷记录触发客观题自动判分。
     */
    public Map<String, Object> finish(Long id) {
        Exam exam = examMapper.selectById(id);
        if (exam == null) {
            throw new BizException("考试不存在");
        }
        if (exam.getStatus() != null && exam.getStatus() == STATUS_FINISHED) {
            throw new BizException("该考试已结束");
        }
        exam.setStatus(STATUS_FINISHED);
        examMapper.updateById(exam);

        int timeout = examRecordMapper.update(null, new LambdaUpdateWrapper<ExamRecord>()
                .eq(ExamRecord::getExamId, id)
                .eq(ExamRecord::getStatus, 0)
                .set(ExamRecord::getStatus, 3));

        List<ExamRecord> submitted = examRecordMapper.selectList(new LambdaQueryWrapper<ExamRecord>()
                .eq(ExamRecord::getExamId, id)
                .eq(ExamRecord::getStatus, 1));
        int graded = 0;
        for (ExamRecord record : submitted) {
            gradingService.gradeObjective(record.getId());
            graded++;
        }
        Long total = examRecordMapper.selectCount(new LambdaQueryWrapper<ExamRecord>()
                .eq(ExamRecord::getExamId, id));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("records", total == null ? 0 : total.intValue());
        result.put("timeout", timeout);
        result.put("graded", graded);
        return result;
    }

    /** 某场考试的参考记录列表。 */
    public List<RecordItem> records(Long examId) {
        Exam exam = examMapper.selectById(examId);
        if (exam == null) {
            throw new BizException("考试不存在");
        }
        List<ExamRecord> records = examRecordMapper.selectList(new LambdaQueryWrapper<ExamRecord>()
                .eq(ExamRecord::getExamId, examId)
                .orderByAsc(ExamRecord::getId));
        if (records.isEmpty()) {
            return List.of();
        }
        Set<Long> studentIds = records.stream().map(ExamRecord::getStudentId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, SysUser> users = new HashMap<>();
        if (!studentIds.isEmpty()) {
            for (SysUser user : sysUserMapper.selectBatchIds(studentIds)) {
                users.put(user.getId(), user);
            }
        }
        List<RecordItem> list = new ArrayList<>(records.size());
        for (ExamRecord record : records) {
            SysUser student = users.get(record.getStudentId());
            RecordItem item = new RecordItem();
            item.setRecordId(record.getId());
            item.setStudentId(record.getStudentId());
            item.setStudentName(student == null ? null : student.getRealName());
            item.setStudentNo(student == null ? null : student.getUsername());
            item.setStatus(record.getStatus());
            item.setStatusName(recordStatusName(record.getStatus()));
            item.setTotalScore(scale(record.getTotalScore()));
            item.setSubmitTime(record.getSubmitTime());
            item.setSwitchCount(record.getSwitchCount());
            list.add(item);
        }
        return list;
    }

    // ==================== 学生端 ====================

    /** 我的考试：所在班级所有已发布及之后的考试。 */
    public List<StudentExamVO> studentList() {
        Long studentId = SecurityUtils.currentId();
        List<Long> classIds = classStudentMapper.selectList(new LambdaQueryWrapper<ClassStudent>()
                        .eq(ClassStudent::getStudentId, studentId)).stream()
                .map(ClassStudent::getClassId).filter(Objects::nonNull).distinct().toList();
        if (classIds.isEmpty()) {
            return List.of();
        }
        List<Exam> exams = examMapper.selectList(new LambdaQueryWrapper<Exam>()
                .in(Exam::getClassId, classIds)
                .ge(Exam::getStatus, STATUS_PUBLISHED)
                .orderByDesc(Exam::getStartTime));
        if (exams.isEmpty()) {
            return List.of();
        }
        List<Long> examIds = exams.stream().map(Exam::getId).toList();
        Map<Long, ExamRecord> myRecords = new HashMap<>();
        for (ExamRecord record : examRecordMapper.selectList(new LambdaQueryWrapper<ExamRecord>()
                .eq(ExamRecord::getStudentId, studentId)
                .in(ExamRecord::getExamId, examIds))) {
            myRecords.put(record.getExamId(), record);
        }
        Map<Long, Paper> papers = new HashMap<>();
        Set<Long> paperIds = exams.stream().map(Exam::getPaperId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (!paperIds.isEmpty()) {
            for (Paper paper : paperMapper.selectBatchIds(paperIds)) {
                papers.put(paper.getId(), paper);
            }
        }
        Map<Long, SysClass> classes = new HashMap<>();
        for (SysClass clazz : sysClassMapper.selectBatchIds(new HashSet<>(classIds))) {
            classes.put(clazz.getId(), clazz);
        }
        LocalDateTime now = LocalDateTime.now();
        List<StudentExamVO> list = new ArrayList<>(exams.size());
        for (Exam exam : exams) {
            ExamRecord record = myRecords.get(exam.getId());
            Paper paper = exam.getPaperId() == null ? null : papers.get(exam.getPaperId());
            SysClass clazz = exam.getClassId() == null ? null : classes.get(exam.getClassId());
            StudentExamVO vo = new StudentExamVO();
            vo.setId(exam.getId());
            vo.setTitle(exam.getTitle());
            vo.setClassName(clazz == null ? null : clazz.getName());
            vo.setStartTime(exam.getStartTime());
            vo.setEndTime(exam.getEndTime());
            vo.setDuration(exam.getDuration());
            int effective = effectiveStatus(exam, now);
            vo.setStatus(effective);
            vo.setStatusName(examStatusName(effective));
            vo.setRecordId(record == null ? null : record.getId());
            vo.setRecordStatus(record == null ? null : record.getStatus());
            vo.setScore(record == null || record.getStatus() == null || record.getStatus() == 0
                    ? null : scale(record.getTotalScore()));
            vo.setFullScore(paper == null ? null : paper.getTotalScore());
            boolean inWindow = exam.getStartTime() != null && exam.getEndTime() != null
                    && !now.isBefore(exam.getStartTime()) && !now.isAfter(exam.getEndTime());
            vo.setCanStart(inWindow && exam.getStatus() != null && exam.getStatus() >= STATUS_PUBLISHED
                    && exam.getStatus() != STATUS_FINISHED
                    && (record == null || record.getStatus() == null || record.getStatus() == 0));
            list.add(vo);
        }
        return list;
    }

    /**
     * 开始考试：校验时间窗与班级，已有作答中记录时断点续考；
     * 首次进入创建考试记录并预生成全部作答明细。
     */
    public StartExamVO start(Long examId) {
        Exam exam = examMapper.selectById(examId);
        if (exam == null) {
            throw new BizException("考试不存在");
        }
        Long studentId = SecurityUtils.currentId();
        LocalDateTime now = LocalDateTime.now();
        checkStartable(exam, now);

        Long relation = classStudentMapper.selectCount(new LambdaQueryWrapper<ClassStudent>()
                .eq(ClassStudent::getClassId, exam.getClassId())
                .eq(ClassStudent::getStudentId, studentId));
        if (relation == null || relation == 0) {
            throw new BizException("你不属于该考试的参考班级");
        }

        ExamRecord record = examRecordMapper.selectOne(new LambdaQueryWrapper<ExamRecord>()
                .eq(ExamRecord::getExamId, examId)
                .eq(ExamRecord::getStudentId, studentId));
        if (record != null) {
            if (record.getStatus() != null && record.getStatus() != 0) {
                throw new BizException("你已提交该场考试，不能重复作答");
            }
            // 预置记录（含教师端批量生成的空白答卷）没有开始时间，首次进入时补记
            if (record.getStartTime() == null) {
                ExamRecord patch = new ExamRecord();
                patch.setId(record.getId());
                patch.setStartTime(now);
                examRecordMapper.updateById(patch);
                record.setStartTime(now);
            }
            StartExamVO vo = buildPaperView(record);
            if (vo.getRemainingSeconds() != null && vo.getRemainingSeconds() <= 0) {
                autoSubmit(record);
                throw new BizException("考试已结束，答案已自动提交");
            }
            return vo;
        }

        record = new ExamRecord();
        record.setExamId(examId);
        record.setStudentId(studentId);
        record.setClassId(exam.getClassId());
        record.setStartTime(now);
        record.setStatus(0);
        record.setObjectiveScore(ZERO);
        record.setSubjectiveScore(ZERO);
        record.setTotalScore(ZERO);
        record.setSwitchCount(0);
        record.setDurationSec(0);
        record.setCreatedAt(now);
        examRecordMapper.insert(record);
        createAnswerRecords(record, exam);
        return buildPaperView(record);
    }

    /** 组装作答页数据：试卷题目只含作答字段，不含答案与解析。 */
    public StartExamVO buildPaperView(ExamRecord record) {
        Exam exam = examMapper.selectById(record.getExamId());
        if (exam == null) {
            throw new BizException("考试不存在");
        }
        Paper paper = exam.getPaperId() == null ? null : paperMapper.selectById(exam.getPaperId());
        if (paper == null) {
            throw new BizException("试卷不存在");
        }
        StartExamVO vo = new StartExamVO();
        vo.setRecordId(record.getId());
        vo.setExamId(exam.getId());
        vo.setTitle(exam.getTitle());
        vo.setDuration(exam.getDuration());
        vo.setRemainingSeconds(remainingSeconds(exam, record));

        ExamPaperVO paperVO = new ExamPaperVO();
        paperVO.setId(paper.getId());
        paperVO.setTitle(paper.getTitle());
        paperVO.setTotalScore(paper.getTotalScore());
        List<PaperQuestion> paperQuestions = paperQuestionMapper.selectList(new LambdaQueryWrapper<PaperQuestion>()
                .eq(PaperQuestion::getPaperId, paper.getId())
                .orderByAsc(PaperQuestion::getSort));
        Map<Long, Question> questions = questions(paperQuestions.stream()
                .map(PaperQuestion::getQuestionId).toList());
        List<ExamPaperVO.QuestionItem> items = new ArrayList<>(paperQuestions.size());
        for (PaperQuestion paperQuestion : paperQuestions) {
            Question question = questions.get(paperQuestion.getQuestionId());
            if (question == null) {
                continue;
            }
            ExamPaperVO.QuestionItem item = new ExamPaperVO.QuestionItem();
            item.setId(question.getId());
            item.setType(question.getType());
            item.setTypeName(typeName(question.getType()));
            item.setStem(question.getStem());
            item.setOptions(JsonUtil.toOptionList(question.getOptions()));
            item.setScore(paperQuestion.getScore());
            item.setSort(paperQuestion.getSort());
            items.add(item);
        }
        paperVO.setQuestions(items);
        vo.setPaper(paperVO);

        Map<String, String> savedAnswers = new LinkedHashMap<>();
        for (AnswerRecord answer : answerRecordMapper.selectList(new LambdaQueryWrapper<AnswerRecord>()
                .eq(AnswerRecord::getRecordId, record.getId()))) {
            if (answer.getContent() != null && !answer.getContent().isBlank()) {
                savedAnswers.put(String.valueOf(answer.getQuestionId()), answer.getContent());
            }
        }
        vo.setSavedAnswers(savedAnswers);
        return vo;
    }

    // ==================== 内部工具 ====================

    private void checkStartable(Exam exam, LocalDateTime now) {
        if (exam.getStatus() == null || exam.getStatus() < STATUS_PUBLISHED) {
            throw new BizException("考试尚未发布");
        }
        if (exam.getStatus() == STATUS_FINISHED) {
            throw new BizException("考试已结束");
        }
        if (exam.getEndTime() != null && now.isAfter(exam.getEndTime())) {
            throw new BizException("考试已结束");
        }
        if (exam.getStartTime() != null && now.isBefore(exam.getStartTime())) {
            throw new BizException("考试尚未开始");
        }
    }

    /** 时间耗尽时自动交卷并判客观题。 */
    private void autoSubmit(ExamRecord record) {
        LocalDateTime now = LocalDateTime.now();
        record.setStatus(1);
        record.setSubmitTime(now);
        int seconds = record.getStartTime() == null ? 0
                : (int) Math.max(0, Duration.between(record.getStartTime(), now).getSeconds());
        record.setDurationSec(seconds);
        examRecordMapper.updateById(record);
        gradingService.gradeObjective(record.getId());
    }

    /** 预生成每道题的作答明细，便于后续仅做更新。 */
    private void createAnswerRecords(ExamRecord record, Exam exam) {
        if (exam.getPaperId() == null) {
            return;
        }
        List<PaperQuestion> paperQuestions = paperQuestionMapper.selectList(new LambdaQueryWrapper<PaperQuestion>()
                .eq(PaperQuestion::getPaperId, exam.getPaperId()));
        if (paperQuestions.isEmpty()) {
            return;
        }
        Map<Long, Question> questions = questions(paperQuestions.stream()
                .map(PaperQuestion::getQuestionId).toList());
        for (PaperQuestion paperQuestion : paperQuestions) {
            Question question = questions.get(paperQuestion.getQuestionId());
            AnswerRecord answer = new AnswerRecord();
            answer.setRecordId(record.getId());
            answer.setExamId(exam.getId());
            answer.setQuestionId(paperQuestion.getQuestionId());
            answer.setContent(null);
            answer.setScore(null);
            answer.setAutoScored(question != null && !"SHORT".equals(question.getType()) ? 1 : 0);
            answerRecordMapper.insert(answer);
        }
    }

    private Integer remainingSeconds(Exam exam, ExamRecord record) {
        LocalDateTime now = LocalDateTime.now();
        long remain = Long.MAX_VALUE;
        if (exam.getEndTime() != null) {
            remain = Duration.between(now, exam.getEndTime()).getSeconds();
        }
        // 作答时长上限与考试时间窗取较小值：即使记录缺少开始时间，也不能超过试卷时长
        if (exam.getDuration() != null && exam.getDuration() > 0) {
            LocalDateTime begin = record.getStartTime() == null ? now : record.getStartTime();
            long left = exam.getDuration() * 60L - Duration.between(begin, now).getSeconds();
            remain = Math.min(remain, left);
        }
        if (remain == Long.MAX_VALUE) {
            remain = 0;
        }
        return (int) Math.max(0, Math.min(remain, Integer.MAX_VALUE));
    }

    private void fillExam(Exam exam, ExamForm form) {
        exam.setPaperId(form.getPaperId());
        exam.setTitle(form.getTitle());
        exam.setClassId(form.getClassId());
        exam.setStartTime(form.getStartTime());
        exam.setEndTime(form.getEndTime());
        exam.setDuration(form.getDuration());
        exam.setAntiCheat(form.getAntiCheat() == null ? null : JsonUtil.toJson(form.getAntiCheat()));
    }

    private void validateForm(ExamForm form) {
        if (form.getStartTime() != null && form.getEndTime() != null
                && !form.getEndTime().isAfter(form.getStartTime())) {
            throw new BizException("结束时间必须晚于开始时间");
        }
    }

    private void applyStatusFilter(LambdaQueryWrapper<Exam> wrapper, Integer status) {
        if (status == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        switch (status) {
            case 0 -> wrapper.eq(Exam::getStatus, 0);
            case 1 -> wrapper.eq(Exam::getStatus, STATUS_PUBLISHED).ge(Exam::getEndTime, now);
            case 2 -> wrapper.in(Exam::getStatus, STATUS_PUBLISHED, 2)
                    .le(Exam::getStartTime, now)
                    .ge(Exam::getEndTime, now);
            case 3 -> wrapper.and(x -> x.eq(Exam::getStatus, STATUS_FINISHED)
                    .or(y -> y.ne(Exam::getStatus, 0).le(Exam::getEndTime, now)));
            default -> {
            }
        }
    }

    private List<ExamVO> fill(List<Exam> exams) {
        if (exams.isEmpty()) {
            return List.of();
        }
        List<Long> examIds = exams.stream().map(Exam::getId).toList();
        Set<Long> paperIds = exams.stream().map(Exam::getPaperId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> classIds = exams.stream().map(Exam::getClassId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<Long, Paper> papers = new HashMap<>();
        if (!paperIds.isEmpty()) {
            for (Paper paper : paperMapper.selectBatchIds(paperIds)) {
                papers.put(paper.getId(), paper);
            }
        }
        Map<Long, SysClass> classes = new HashMap<>();
        if (!classIds.isEmpty()) {
            for (SysClass clazz : sysClassMapper.selectBatchIds(classIds)) {
                classes.put(clazz.getId(), clazz);
            }
        }
        Map<Long, Long> participantCounts = new HashMap<>();
        if (!classIds.isEmpty()) {
            for (ClassStudent relation : classStudentMapper.selectList(new LambdaQueryWrapper<ClassStudent>()
                    .in(ClassStudent::getClassId, classIds))) {
                participantCounts.merge(relation.getClassId(), 1L, Long::sum);
            }
        }
        Map<Long, List<ExamRecord>> recordGroups = examRecordMapper.selectList(
                        new LambdaQueryWrapper<ExamRecord>().in(ExamRecord::getExamId, examIds)).stream()
                .collect(Collectors.groupingBy(ExamRecord::getExamId));

        LocalDateTime now = LocalDateTime.now();
        List<ExamVO> list = new ArrayList<>(exams.size());
        for (Exam exam : exams) {
            Paper paper = exam.getPaperId() == null ? null : papers.get(exam.getPaperId());
            SysClass clazz = exam.getClassId() == null ? null : classes.get(exam.getClassId());
            List<ExamRecord> records = recordGroups.getOrDefault(exam.getId(), List.of());
            List<ExamRecord> submitted = records.stream()
                    .filter(r -> r.getStatus() != null && (r.getStatus() == 1 || r.getStatus() == 2))
                    .toList();
            BigDecimal total = ZERO;
            for (ExamRecord record : submitted) {
                total = total.add(record.getTotalScore() == null ? ZERO : record.getTotalScore());
            }
            int effective = effectiveStatus(exam, now);
            ExamVO vo = new ExamVO();
            vo.setId(exam.getId());
            vo.setTitle(exam.getTitle());
            vo.setPaperId(exam.getPaperId());
            vo.setPaperTitle(paper == null ? null : paper.getTitle());
            vo.setClassId(exam.getClassId());
            vo.setClassName(clazz == null ? null : clazz.getName());
            vo.setStartTime(exam.getStartTime());
            vo.setEndTime(exam.getEndTime());
            vo.setDuration(exam.getDuration());
            vo.setStatus(effective);
            vo.setStatusName(examStatusName(effective));
            vo.setParticipants(participantCounts.getOrDefault(exam.getClassId(), 0L).intValue());
            vo.setSubmitted(submitted.size());
            vo.setAvgScore(submitted.isEmpty() ? ZERO
                    : total.divide(BigDecimal.valueOf(submitted.size()), 1, RoundingMode.HALF_UP));
            vo.setCreatedAt(exam.getCreatedAt());
            list.add(vo);
        }
        return list;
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

    // ==================== 状态与名称 ====================

    /** 结合当前时间折算展示状态。 */
    public static int effectiveStatus(Exam exam) {
        return effectiveStatus(exam, LocalDateTime.now());
    }

    public static int effectiveStatus(Exam exam, LocalDateTime now) {
        int status = exam.getStatus() == null ? 0 : exam.getStatus();
        if (status == STATUS_DRAFT || status == STATUS_FINISHED) {
            return status;
        }
        if (exam.getEndTime() != null && now.isAfter(exam.getEndTime())) {
            return STATUS_FINISHED;
        }
        if (exam.getStartTime() != null && now.isBefore(exam.getStartTime())) {
            return STATUS_PUBLISHED;
        }
        return 2;
    }

    public static String examStatusName(int status) {
        return switch (status) {
            case 0 -> "草稿";
            case 1 -> "已发布";
            case 2 -> "进行中";
            case 3 -> "已结束";
            default -> "未知";
        };
    }

    public static String recordStatusName(Integer status) {
        if (status == null) {
            return "";
        }
        return switch (status) {
            case 0 -> "作答中";
            case 1 -> "待阅卷";
            case 2 -> "已阅卷";
            case 3 -> "超时未交";
            default -> "未知";
        };
    }

    public static String typeName(String type) {
        return switch (type == null ? "" : type) {
            case "SINGLE" -> "单选题";
            case "MULTI" -> "多选题";
            case "JUDGE" -> "判断题";
            case "BLANK" -> "填空题";
            case "SHORT" -> "简答题";
            default -> "综合题";
        };
    }

    private BigDecimal scale(BigDecimal value) {
        return (value == null ? ZERO : value).setScale(1, RoundingMode.HALF_UP);
    }

    /** 参考记录列表项。 */
    @Data
    public static class RecordItem {

        private Long recordId;

        private Long studentId;

        private String studentName;

        /** 学号，即登录账号 */
        private String studentNo;

        private Integer status;

        private String statusName;

        private BigDecimal totalScore;

        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime submitTime;

        private Integer switchCount;
    }
}
