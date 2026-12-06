package com.hrbcu.smartexam.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hrbcu.smartexam.common.BizException;
import com.hrbcu.smartexam.common.JsonUtil;
import com.hrbcu.smartexam.common.PageResult;
import com.hrbcu.smartexam.dto.GradingAnswerVO;
import com.hrbcu.smartexam.dto.GradingRecordVO;
import com.hrbcu.smartexam.dto.PendingVO;
import com.hrbcu.smartexam.entity.AnswerRecord;
import com.hrbcu.smartexam.entity.Exam;
import com.hrbcu.smartexam.entity.ExamRecord;
import com.hrbcu.smartexam.entity.Paper;
import com.hrbcu.smartexam.entity.PaperQuestion;
import com.hrbcu.smartexam.entity.Question;
import com.hrbcu.smartexam.entity.SysUser;
import com.hrbcu.smartexam.llm.AiGrade;
import com.hrbcu.smartexam.llm.LlmService;
import com.hrbcu.smartexam.mapper.AnswerRecordMapper;
import com.hrbcu.smartexam.mapper.ExamMapper;
import com.hrbcu.smartexam.mapper.ExamRecordMapper;
import com.hrbcu.smartexam.mapper.PaperMapper;
import com.hrbcu.smartexam.mapper.PaperQuestionMapper;
import com.hrbcu.smartexam.mapper.QuestionMapper;
import com.hrbcu.smartexam.mapper.SysUserMapper;
import com.hrbcu.smartexam.security.SecurityUtils;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * 阅卷服务：客观题自动判分、主观题人工/AI 评分与分数汇总。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GradingService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final AnswerRecordMapper answerRecordMapper;
    private final ExamRecordMapper examRecordMapper;
    private final ExamMapper examMapper;
    private final PaperMapper paperMapper;
    private final PaperQuestionMapper paperQuestionMapper;
    private final QuestionMapper questionMapper;
    private final SysUserMapper sysUserMapper;
    private final LlmService llmService;

    // ==================== 待阅卷 ====================

    /** 待阅卷分页，pendingCount 为该记录未评分的主观题数量。 */
    public PageResult<PendingVO> pending(Long examId, long page, long size) {
        LambdaQueryWrapper<ExamRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(examId != null, ExamRecord::getExamId, examId);
        wrapper.eq(ExamRecord::getStatus, 1);
        wrapper.orderByAsc(ExamRecord::getSubmitTime).orderByAsc(ExamRecord::getId);
        Page<ExamRecord> result = examRecordMapper.selectPage(new Page<>(page, size), wrapper);
        List<ExamRecord> records = result.getRecords();
        if (records.isEmpty()) {
            return PageResult.of(List.of(), result.getTotal(), result.getCurrent(), result.getSize());
        }

        List<Long> recordIds = records.stream().map(ExamRecord::getId).toList();
        List<AnswerRecord> answers = answerRecordMapper.selectList(new LambdaQueryWrapper<AnswerRecord>()
                .in(AnswerRecord::getRecordId, recordIds));
        Map<Long, Question> questions = questions(answers.stream().map(AnswerRecord::getQuestionId).toList());
        Map<Long, Integer> pendingMap = new HashMap<>();
        for (AnswerRecord answer : answers) {
            Question question = questions.get(answer.getQuestionId());
            if (question != null && "SHORT".equals(question.getType()) && answer.getScore() == null) {
                pendingMap.merge(answer.getRecordId(), 1, Integer::sum);
            }
        }

        Set<Long> studentIds = records.stream().map(ExamRecord::getStudentId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, SysUser> userMap = users(studentIds);

        List<PendingVO> list = new ArrayList<>(records.size());
        for (ExamRecord record : records) {
            SysUser student = userMap.get(record.getStudentId());
            PendingVO vo = new PendingVO();
            vo.setRecordId(record.getId());
            vo.setStudentName(student == null ? null : student.getRealName());
            vo.setStudentNo(student == null ? null : student.getUsername());
            vo.setSubmitTime(record.getSubmitTime());
            vo.setObjectiveScore(scale(record.getObjectiveScore()));
            vo.setSubjectiveScore(scale(record.getSubjectiveScore()));
            vo.setTotalScore(scale(record.getTotalScore()));
            vo.setPendingCount(pendingMap.getOrDefault(record.getId(), 0));
            list.add(vo);
        }
        return PageResult.of(list, result.getTotal(), result.getCurrent(), result.getSize());
    }

    /** 阅卷详情：按试卷顺序返回每道题的作答与评分信息。 */
    public GradingRecordVO detail(Long recordId) {
        ExamRecord record = examRecordMapper.selectById(recordId);
        if (record == null) {
            throw new BizException("考试记录不存在");
        }
        Exam exam = examMapper.selectById(record.getExamId());
        if (exam == null) {
            throw new BizException("考试不存在");
        }
        GradingRecordVO vo = new GradingRecordVO();
        vo.setRecord(recordInfo(record));
        vo.setExam(examInfo(exam));
        SysUser student = sysUserMapper.selectById(record.getStudentId());
        if (student != null) {
            GradingRecordVO.Student s = new GradingRecordVO.Student();
            s.setRealName(student.getRealName());
            s.setUsername(student.getUsername());
            vo.setStudent(s);
        }

        List<GradingAnswerVO> answerVos = new ArrayList<>();
        if (exam.getPaperId() != null) {
            List<PaperQuestion> paperQuestions = paperQuestionMapper.selectList(new LambdaQueryWrapper<PaperQuestion>()
                    .eq(PaperQuestion::getPaperId, exam.getPaperId())
                    .orderByAsc(PaperQuestion::getSort));
            List<Long> questionIds = paperQuestions.stream().map(PaperQuestion::getQuestionId).toList();
            Map<Long, Question> questions = questions(questionIds);
            Map<Long, AnswerRecord> answerMap = answerRecordMapper.selectList(new LambdaQueryWrapper<AnswerRecord>()
                            .eq(AnswerRecord::getRecordId, recordId)).stream()
                    .collect(Collectors.toMap(AnswerRecord::getQuestionId, a -> a, (a, b) -> a));
            for (PaperQuestion paperQuestion : paperQuestions) {
                Question question = questions.get(paperQuestion.getQuestionId());
                AnswerRecord answer = answerMap.get(paperQuestion.getQuestionId());
                if (question == null || answer == null) {
                    continue;
                }
                GradingAnswerVO item = new GradingAnswerVO();
                item.setAnswerId(answer.getId());
                item.setQuestionId(question.getId());
                item.setType(question.getType());
                item.setTypeName(typeName(question.getType()));
                item.setStem(question.getStem());
                item.setOptions(JsonUtil.toOptionList(question.getOptions()));
                item.setStandardAnswer(question.getAnswer());
                item.setAnalysis(question.getAnalysis());
                item.setContent(answer.getContent());
                item.setScore(answer.getScore());
                item.setFullScore(paperQuestion.getScore());
                item.setComment(answer.getComment());
                item.setAiConfidence(answer.getAiConfidence());
                item.setGraded(answer.getScore() != null);
                answerVos.add(item);
            }
        }
        vo.setAnswers(answerVos);
        return vo;
    }

    // ==================== 主观题评分 ====================

    /** 教师单题给分，随后重算整卷分数，主观题全部评完则置为已阅卷。 */
    public void gradeAnswer(Long answerId, BigDecimal score, String comment) {
        AnswerRecord answer = answerRecordMapper.selectById(answerId);
        if (answer == null) {
            throw new BizException("作答记录不存在");
        }
        Question question = questionMapper.selectById(answer.getQuestionId());
        if (question == null) {
            throw new BizException("题目不存在");
        }
        BigDecimal fullScore = fullScore(answer.getExamId(), question);
        BigDecimal value = score == null ? ZERO : score;
        if (value.compareTo(ZERO) < 0) {
            value = ZERO;
        }
        if (value.compareTo(fullScore) > 0) {
            value = fullScore;
        }
        answer.setScore(scale(value));
        answer.setComment(truncate(comment));
        answer.setAutoScored(0);
        answer.setGradedBy(SecurityUtils.currentId());
        answer.setGradedAt(LocalDateTime.now());
        answerRecordMapper.updateById(answer);
        aggregate(answer.getRecordId(), true);
    }

    /** AI 评分建议，只返回建议不直接写入分数。 */
    public AiSuggest aiSuggest(Long answerId) {
        AnswerRecord answer = answerRecordMapper.selectById(answerId);
        if (answer == null) {
            throw new BizException("作答记录不存在");
        }
        Question question = questionMapper.selectById(answer.getQuestionId());
        if (question == null) {
            throw new BizException("题目不存在");
        }
        BigDecimal fullScore = fullScore(answer.getExamId(), question);
        AiSuggest suggest = new AiSuggest();
        suggest.setFullScore(scale(fullScore));
        if (isBlank(answer.getContent())) {
            suggest.setScore(ZERO);
            suggest.setReason("学生未作答，建议 0 分");
            suggest.setConfidence(BigDecimal.ONE.setScale(2, RoundingMode.HALF_UP));
            suggest.setFallback(false);
            return suggest;
        }
        AiGrade grade;
        try {
            grade = llmService.grade(question, answer.getContent(), fullScore.doubleValue(), SecurityUtils.currentId());
        } catch (Exception e) {
            log.warn("AI 评分建议失败：{}", e.getMessage());
            grade = new AiGrade(0, "模型暂时不可用，请人工评分", 0, true);
        }
        BigDecimal confidence = toConfidence(grade.getConfidence());
        suggest.setScore(scale(BigDecimal.valueOf(grade.getScore())));
        suggest.setReason(grade.getReason());
        suggest.setConfidence(confidence);
        suggest.setFallback(grade.isFallback());
        // 仅记录置信度，分数仍由教师确认
        answer.setAiConfidence(confidence);
        answerRecordMapper.updateById(answer);
        return suggest;
    }

    /** 完成阅卷：汇总分数并置为已阅卷。 */
    public BigDecimal finish(Long recordId) {
        ExamRecord record = examRecordMapper.selectById(recordId);
        if (record == null) {
            throw new BizException("考试记录不存在");
        }
        aggregate(recordId, false);
        record = examRecordMapper.selectById(recordId);
        record.setStatus(2);
        if (record.getSubmitTime() == null) {
            record.setSubmitTime(LocalDateTime.now());
        }
        examRecordMapper.updateById(record);
        return scale(record.getTotalScore());
    }

    /** 整场考试批量 AI 阅卷：串行调用，写入建议分与评语，等待教师确认。 */
    public Map<String, Object> autoGradeExam(Long examId) {
        Exam exam = examMapper.selectById(examId);
        if (exam == null) {
            throw new BizException("考试不存在");
        }
        List<ExamRecord> records = examRecordMapper.selectList(new LambdaQueryWrapper<ExamRecord>()
                .eq(ExamRecord::getExamId, examId)
                .eq(ExamRecord::getStatus, 1)
                .orderByAsc(ExamRecord::getId));
        Map<Long, BigDecimal> fullScores = fullScoreMap(exam);
        int answerCount = 0;
        int recordCount = 0;
        for (ExamRecord record : records) {
            List<AnswerRecord> answers = answerRecordMapper.selectList(new LambdaQueryWrapper<AnswerRecord>()
                    .eq(AnswerRecord::getRecordId, record.getId()));
            Map<Long, Question> questions = questions(answers.stream().map(AnswerRecord::getQuestionId).toList());
            boolean touched = false;
            for (AnswerRecord answer : answers) {
                Question question = questions.get(answer.getQuestionId());
                if (question == null || !"SHORT".equals(question.getType()) || answer.getScore() != null) {
                    continue;
                }
                BigDecimal fullScore = fullScores.getOrDefault(question.getId(),
                        question.getScore() == null ? ZERO : question.getScore());
                AiGrade grade;
                try {
                    if (isBlank(answer.getContent())) {
                        grade = new AiGrade(0, "学生未作答", 1, false);
                    } else {
                        grade = llmService.grade(question, answer.getContent(), fullScore.doubleValue(),
                                SecurityUtils.currentId());
                    }
                } catch (Exception e) {
                    log.warn("批量 AI 阅卷跳过作答 {}：{}", answer.getId(), e.getMessage());
                    continue;
                }
                answer.setScore(scale(BigDecimal.valueOf(grade.getScore())));
                answer.setComment(truncate(grade.getReason()));
                answer.setAiConfidence(toConfidence(grade.getConfidence()));
                // 保持 0，等待教师确认后再置为人工评分
                answer.setAutoScored(0);
                answer.setGradedAt(LocalDateTime.now());
                answerRecordMapper.updateById(answer);
                answerCount++;
                touched = true;
            }
            if (touched) {
                aggregate(record.getId(), false);
                recordCount++;
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("answers", answerCount);
        result.put("records", recordCount);
        return result;
    }

    // ==================== 统一判分入口 ====================

    /**
     * 客观题自动判分：SINGLE/JUDGE 直接比对，MULTI 忽略顺序，BLANK 去空白后比对；
     * 判完汇总 objective_score / subjective_score / total_score。
     */
    public void gradeObjective(Long recordId) {
        ExamRecord record = examRecordMapper.selectById(recordId);
        if (record == null) {
            return;
        }
        List<AnswerRecord> answers = answerRecordMapper.selectList(new LambdaQueryWrapper<AnswerRecord>()
                .eq(AnswerRecord::getRecordId, recordId));
        if (answers.isEmpty()) {
            aggregate(recordId, true);
            return;
        }
        Map<Long, Question> questions = questions(answers.stream().map(AnswerRecord::getQuestionId).toList());
        Map<Long, BigDecimal> fullScores = fullScoreMap(examMapper.selectById(record.getExamId()));
        LocalDateTime now = LocalDateTime.now();
        for (AnswerRecord answer : answers) {
            Question question = questions.get(answer.getQuestionId());
            if (question == null || !isObjective(question.getType())) {
                continue;
            }
            BigDecimal fullScore = fullScores.getOrDefault(question.getId(),
                    question.getScore() == null ? ZERO : question.getScore());
            boolean correct = matchAnswer(question, answer.getContent());
            answer.setScore(scale(correct ? fullScore : ZERO));
            answer.setAutoScored(1);
            answer.setGradedAt(now);
            answerRecordMapper.updateById(answer);
        }
        aggregate(recordId, true);
    }

    /** 未评分的主观题数量。 */
    public int pendingSubjective(Long recordId) {
        List<AnswerRecord> answers = answerRecordMapper.selectList(new LambdaQueryWrapper<AnswerRecord>()
                .eq(AnswerRecord::getRecordId, recordId));
        if (answers.isEmpty()) {
            return 0;
        }
        Map<Long, Question> questions = questions(answers.stream().map(AnswerRecord::getQuestionId).toList());
        int count = 0;
        for (AnswerRecord answer : answers) {
            Question question = questions.get(answer.getQuestionId());
            if (question != null && "SHORT".equals(question.getType()) && answer.getScore() == null) {
                count++;
            }
        }
        return count;
    }

    // ==================== 内部工具 ====================

    /** 重算记录分数；markReviewed 为 true 时在主观题全部评完后自动置为已阅卷。 */
    private void aggregate(Long recordId, boolean markReviewed) {
        ExamRecord record = examRecordMapper.selectById(recordId);
        if (record == null) {
            return;
        }
        List<AnswerRecord> answers = answerRecordMapper.selectList(new LambdaQueryWrapper<AnswerRecord>()
                .eq(AnswerRecord::getRecordId, recordId));
        Map<Long, Question> questions = questions(answers.stream().map(AnswerRecord::getQuestionId).toList());
        BigDecimal objective = ZERO;
        BigDecimal subjective = ZERO;
        boolean pending = false;
        for (AnswerRecord answer : answers) {
            Question question = questions.get(answer.getQuestionId());
            BigDecimal score = answer.getScore() == null ? ZERO : answer.getScore();
            if (question != null && "SHORT".equals(question.getType())) {
                subjective = subjective.add(score);
                if (answer.getScore() == null) {
                    pending = true;
                }
            } else if (question != null) {
                objective = objective.add(score);
            } else if (answer.getScore() == null) {
                pending = true;
            } else {
                subjective = subjective.add(score);
            }
        }
        record.setObjectiveScore(scale(objective));
        record.setSubjectiveScore(scale(subjective));
        record.setTotalScore(scale(objective.add(subjective)));
        if (markReviewed && record.getStatus() != null && record.getStatus() == 1 && !pending) {
            record.setStatus(2);
        }
        examRecordMapper.updateById(record);
    }

    private Map<Long, BigDecimal> fullScoreMap(Exam exam) {
        if (exam == null || exam.getPaperId() == null) {
            return Map.of();
        }
        List<PaperQuestion> list = paperQuestionMapper.selectList(new LambdaQueryWrapper<PaperQuestion>()
                .eq(PaperQuestion::getPaperId, exam.getPaperId()));
        Map<Long, BigDecimal> map = new HashMap<>();
        for (PaperQuestion paperQuestion : list) {
            map.put(paperQuestion.getQuestionId(),
                    paperQuestion.getScore() == null ? ZERO : paperQuestion.getScore());
        }
        return map;
    }

    private BigDecimal fullScore(Long examId, Question question) {
        Exam exam = examMapper.selectById(examId);
        Map<Long, BigDecimal> map = fullScoreMap(exam);
        BigDecimal score = map.get(question.getId());
        if (score == null) {
            score = question.getScore();
        }
        return score == null ? ZERO : score;
    }

    private Map<Long, Question> questions(Collection<Long> ids) {
        Set<Long> distinct = ids == null ? Set.of() : ids.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (distinct.isEmpty()) {
            return Map.of();
        }
        return questionMapper.selectBatchIds(distinct).stream()
                .collect(Collectors.toMap(Question::getId, q -> q, (a, b) -> a));
    }

    private Map<Long, SysUser> users(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        return sysUserMapper.selectBatchIds(new HashSet<>(ids)).stream()
                .collect(Collectors.toMap(SysUser::getId, u -> u, (a, b) -> a));
    }

    private boolean isObjective(String type) {
        return "SINGLE".equals(type) || "MULTI".equals(type) || "JUDGE".equals(type) || "BLANK".equals(type);
    }

    /** 统一答案比对入口，空标准答案视为不可判分。 */
    private boolean matchAnswer(Question question, String content) {
        String standard = question.getAnswer() == null ? "" : question.getAnswer();
        String student = content == null ? "" : content;
        if (standard.isBlank()) {
            return false;
        }
        return switch (question.getType() == null ? "" : question.getType()) {
            case "SINGLE", "JUDGE" -> normalizeSingle(question.getType(), standard)
                    .equals(normalizeSingle(question.getType(), student));
            case "MULTI" -> normalizeMulti(standard).equals(normalizeMulti(student));
            case "BLANK" -> matchBlank(standard, student);
            default -> false;
        };
    }

    private String normalizeSingle(String type, String value) {
        String text = normalizeWidth(value).trim();
        if ("JUDGE".equals(type)) {
            String token = text.toUpperCase().replaceAll("[\\s。.、,，]", "");
            return switch (token) {
                case "对", "正确", "T", "TRUE", "√", "YES", "Y", "1", "是", "A" -> "T";
                case "错", "错误", "F", "FALSE", "×", "X", "NO", "N", "0", "否", "B" -> "F";
                default -> token;
            };
        }
        return text.toUpperCase().replaceAll("\\s+", "");
    }

    private String normalizeMulti(String value) {
        String text = normalizeWidth(value).toUpperCase();
        TreeSet<Character> letters = new TreeSet<>();
        for (char c : text.toCharArray()) {
            if (c >= 'A' && c <= 'Z') {
                letters.add(c);
            }
        }
        StringBuilder sb = new StringBuilder();
        for (Character letter : letters) {
            sb.append(letter);
        }
        return sb.toString();
    }

    /** 填空：多个空用 || 分隔，单空内用 | 分隔多个等价答案；去空白后忽略大小写比对。 */
    private boolean matchBlank(String standard, String content) {
        String standardText = normalizeWidth(standard).trim();
        String contentText = normalizeWidth(content).trim();
        String[] standardBlanks = standardText.split("\\|\\|", -1);
        if (standardBlanks.length <= 1) {
            return blankAlternativeMatch(standardText, contentText);
        }
        String[] studentBlanks = contentText.split("\\|\\|", -1);
        if (studentBlanks.length != standardBlanks.length) {
            // 兼容前端用单个 | 连接多个空的情况
            studentBlanks = contentText.split("\\|", -1);
        }
        if (studentBlanks.length != standardBlanks.length) {
            return false;
        }
        for (int i = 0; i < standardBlanks.length; i++) {
            if (!blankAlternativeMatch(standardBlanks[i], studentBlanks[i])) {
                return false;
            }
        }
        return true;
    }

    private boolean blankAlternativeMatch(String standard, String actual) {
        for (String alternative : standard.split("\\|")) {
            if (blankEquals(alternative, actual)) {
                return true;
            }
        }
        return false;
    }

    private boolean blankEquals(String expected, String actual) {
        return normalizeBlank(expected).equals(normalizeBlank(actual));
    }

    private String normalizeBlank(String value) {
        String text = normalizeWidth(value);
        return text.replaceAll("\\s+", "")
                .replace("。", ".")
                .replace("，", ",")
                .replace("“", "\"")
                .replace("”", "\"")
                .toLowerCase();
    }

    /** 全角字符转半角，避免中文输入法造成误判。 */
    private String normalizeWidth(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(value.length());
        for (char c : value.toCharArray()) {
            if (c >= '\uFF01' && c <= '\uFF5E') {
                sb.append((char) (c - 0xFEE0));
            } else if (c == '\u3000') {
                sb.append(' ');
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private GradingRecordVO.RecordInfo recordInfo(ExamRecord record) {
        GradingRecordVO.RecordInfo info = new GradingRecordVO.RecordInfo();
        info.setRecordId(record.getId());
        info.setExamId(record.getExamId());
        info.setStudentId(record.getStudentId());
        info.setStatus(record.getStatus());
        info.setStatusName(recordStatusName(record.getStatus()));
        info.setStartTime(record.getStartTime());
        info.setSubmitTime(record.getSubmitTime());
        info.setDurationSec(record.getDurationSec());
        info.setSwitchCount(record.getSwitchCount());
        info.setObjectiveScore(scale(record.getObjectiveScore()));
        info.setSubjectiveScore(scale(record.getSubjectiveScore()));
        info.setTotalScore(scale(record.getTotalScore()));
        return info;
    }

    private GradingRecordVO.ExamInfo examInfo(Exam exam) {
        GradingRecordVO.ExamInfo info = new GradingRecordVO.ExamInfo();
        info.setId(exam.getId());
        info.setTitle(exam.getTitle());
        info.setPaperId(exam.getPaperId());
        if (exam.getPaperId() != null) {
            Paper paper = paperMapper.selectById(exam.getPaperId());
            info.setPaperTitle(paper == null ? null : paper.getTitle());
        }
        info.setDuration(exam.getDuration());
        info.setStatus(exam.getStatus());
        info.setStatusName(ExamService.examStatusName(ExamService.effectiveStatus(exam)));
        info.setStartTime(exam.getStartTime());
        info.setEndTime(exam.getEndTime());
        return info;
    }

    private static String recordStatusName(Integer status) {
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

    private static String typeName(String type) {
        return switch (type == null ? "" : type) {
            case "SINGLE" -> "单选题";
            case "MULTI" -> "多选题";
            case "JUDGE" -> "判断题";
            case "BLANK" -> "填空题";
            case "SHORT" -> "简答题";
            default -> "综合题";
        };
    }

    private BigDecimal toConfidence(double value) {
        double v = Math.max(0, Math.min(1, value));
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal scale(BigDecimal value) {
        return (value == null ? ZERO : value).setScale(1, RoundingMode.HALF_UP);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() > 480 ? value.substring(0, 480) : value;
    }

    /** AI 评分建议结果。 */
    @Data
    public static class AiSuggest {

        private BigDecimal score;

        private String reason;

        private BigDecimal confidence;

        private BigDecimal fullScore;

        /** 是否由本地规则引擎降级给出 */
        private boolean fallback;
    }
}
