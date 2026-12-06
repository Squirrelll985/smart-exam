package com.hrbcu.smartexam.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hrbcu.smartexam.common.BizException;
import com.hrbcu.smartexam.common.JsonUtil;
import com.hrbcu.smartexam.common.PageResult;
import com.hrbcu.smartexam.dto.AutoPaperRequest;
import com.hrbcu.smartexam.dto.PaperForm;
import com.hrbcu.smartexam.dto.PaperQuestionVO;
import com.hrbcu.smartexam.dto.PaperVO;
import com.hrbcu.smartexam.entity.Exam;
import com.hrbcu.smartexam.entity.Paper;
import com.hrbcu.smartexam.entity.PaperQuestion;
import com.hrbcu.smartexam.entity.Question;
import com.hrbcu.smartexam.entity.Subject;
import com.hrbcu.smartexam.entity.SysUser;
import com.hrbcu.smartexam.mapper.ExamMapper;
import com.hrbcu.smartexam.mapper.PaperMapper;
import com.hrbcu.smartexam.mapper.PaperQuestionMapper;
import com.hrbcu.smartexam.mapper.QuestionMapper;
import com.hrbcu.smartexam.mapper.SubjectMapper;
import com.hrbcu.smartexam.mapper.SysUserMapper;
import com.hrbcu.smartexam.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 试卷业务：手动组卷、按规则自动组卷、试卷明细与删除。
 */
@Service
@RequiredArgsConstructor
public class PaperService {

    private final PaperMapper paperMapper;
    private final PaperQuestionMapper paperQuestionMapper;
    private final QuestionMapper questionMapper;
    private final SubjectMapper subjectMapper;
    private final SysUserMapper sysUserMapper;
    private final ExamMapper examMapper;

    private final Random random = new Random();

    public PageResult<PaperVO> page(Long subjectId, String keyword, long page, long size) {
        long current = Math.max(page, 1);
        long limit = size < 1 ? 10 : Math.min(size, 200);
        LambdaQueryWrapper<Paper> wrapper = new LambdaQueryWrapper<Paper>()
                .eq(subjectId != null, Paper::getSubjectId, subjectId)
                .like(StringUtils.hasText(keyword), Paper::getTitle, keyword)
                .orderByDesc(Paper::getId);
        Page<Paper> result = paperMapper.selectPage(new Page<>(current, limit), wrapper);
        Map<Long, String> subjectNames = subjectNameMap(result.getRecords().stream()
                .map(Paper::getSubjectId).filter(Objects::nonNull).collect(Collectors.toSet()));
        Map<Long, String> creatorNames = creatorNameMap(result.getRecords().stream()
                .map(Paper::getCreatorId).filter(Objects::nonNull).collect(Collectors.toSet()));
        Page<PaperVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(result.getRecords().stream()
                .map(paper -> toVO(paper, subjectNames, creatorNames)).toList());
        return PageResult.of(voPage);
    }

    /**
     * 试卷详情。题目按 sort 顺序返回，已删除的题目直接跳过，避免详情接口整体报错。
     */
    public PaperVO detail(Long id) {
        Paper paper = paperMapper.selectById(id);
        if (paper == null) {
            throw new BizException("试卷不存在");
        }
        Map<Long, String> subjectNames = paper.getSubjectId() == null ? Collections.emptyMap()
                : subjectNameMap(List.of(paper.getSubjectId()));
        Map<Long, String> creatorNames = paper.getCreatorId() == null ? Collections.emptyMap()
                : creatorNameMap(List.of(paper.getCreatorId()));
        PaperVO vo = toVO(paper, subjectNames, creatorNames);
        List<PaperQuestion> links = paperQuestionMapper.selectList(new LambdaQueryWrapper<PaperQuestion>()
                .eq(PaperQuestion::getPaperId, id)
                .orderByAsc(PaperQuestion::getSort)
                .orderByAsc(PaperQuestion::getId));
        if (!links.isEmpty()) {
            List<Long> questionIds = links.stream().map(PaperQuestion::getQuestionId)
                    .filter(Objects::nonNull).distinct().toList();
            Map<Long, Question> questions = new HashMap<>();
            if (!questionIds.isEmpty()) {
                for (Question question : questionMapper.selectBatchIds(questionIds)) {
                    questions.put(question.getId(), question);
                }
            }
            List<PaperQuestionVO> items = new ArrayList<>();
            for (PaperQuestion link : links) {
                Question question = questions.get(link.getQuestionId());
                if (question == null) {
                    continue;
                }
                PaperQuestionVO item = new PaperQuestionVO();
                item.setId(link.getId());
                item.setQuestionId(question.getId());
                item.setType(question.getType());
                item.setTypeName(QuestionService.typeName(question.getType()));
                item.setStem(question.getStem());
                item.setOptions(JsonUtil.toOptionList(question.getOptions()));
                item.setAnswer(question.getAnswer());
                item.setAnalysis(question.getAnalysis());
                item.setDifficulty(question.getDifficulty());
                item.setScore(question.getScore());
                item.setScoreAssigned(link.getScore());
                item.setSort(link.getSort());
                items.add(item);
            }
            vo.setQuestions(items);
        }
        return vo;
    }

    /**
     * 手动组卷。题目必须真实存在且不重复，卷面总分优先取请求值，请求为 0 时按各题分值求和。
     */
    @Transactional
    public PaperVO create(PaperForm form) {
        if (form == null) {
            throw new BizException("请求参数不能为空");
        }
        if (!StringUtils.hasText(form.getTitle())) {
            throw new BizException("试卷标题不能为空");
        }
        Long subjectId = requireSubject(form.getSubjectId());
        List<PaperForm.Item> items = form.getQuestions() == null ? List.of()
                : form.getQuestions().stream().filter(Objects::nonNull).toList();
        if (items.isEmpty()) {
            throw new BizException("请至少选择一道题目");
        }
        Set<Long> questionIds = new HashSet<>();
        for (PaperForm.Item item : items) {
            if (item.getQuestionId() == null) {
                throw new BizException("题目不能为空");
            }
            if (!questionIds.add(item.getQuestionId())) {
                throw new BizException("同一题目不能重复加入试卷");
            }
        }
        Map<Long, Question> questions = questionMapper.selectBatchIds(questionIds).stream()
                .collect(Collectors.toMap(Question::getId, question -> question));
        if (questions.size() != questionIds.size()) {
            throw new BizException("部分题目不存在或已删除");
        }

        Paper paper = new Paper();
        paper.setTitle(form.getTitle().trim());
        paper.setSubjectId(subjectId);
        paper.setDuration(normalizeDuration(form.getDuration()));
        paper.setCreatorId(SecurityUtils.currentId());
        paper.setStatus(1);
        paper.setQuestionCount(items.size());

        List<PaperQuestion> links = new ArrayList<>(items.size());
        BigDecimal sum = BigDecimal.ZERO;
        for (int i = 0; i < items.size(); i++) {
            PaperForm.Item item = items.get(i);
            Question question = questions.get(item.getQuestionId());
            BigDecimal assigned = item.getScore() != null ? item.getScore() : question.getScore();
            if (assigned == null) {
                assigned = BigDecimal.valueOf(2);
            }
            if (assigned.compareTo(BigDecimal.ZERO) < 0) {
                throw new BizException("题目分值不能为负数");
            }
            PaperQuestion link = new PaperQuestion();
            link.setQuestionId(question.getId());
            link.setScore(assigned);
            link.setSort(i + 1);
            links.add(link);
            sum = sum.add(assigned);
        }
        paper.setTotalScore(resolveTotalScore(form.getTotalScore(), sum));
        paperMapper.insert(paper);
        for (PaperQuestion link : links) {
            link.setPaperId(paper.getId());
            paperQuestionMapper.insert(link);
        }
        return detail(paper.getId());
    }

    /**
     * 自动组卷。每种题型先按 used_count 升序取题（先打乱保证同使用次数的题目随机），
     * 题量不足时取满并写入 warnings，不中断整卷生成。
     */
    @Transactional
    public PaperVO auto(AutoPaperRequest request) {
        if (request == null) {
            throw new BizException("请求参数不能为空");
        }
        if (!StringUtils.hasText(request.getTitle())) {
            throw new BizException("试卷标题不能为空");
        }
        Long subjectId = requireSubject(request.getSubjectId());
        List<AutoPaperRequest.Rule> rules = request.getRules() == null ? List.of()
                : request.getRules().stream().filter(Objects::nonNull).toList();
        if (rules.isEmpty()) {
            throw new BizException("请配置组卷规则");
        }
        List<Long> kpIds = request.getKpIds() == null ? List.of()
                : request.getKpIds().stream().filter(Objects::nonNull).distinct().toList();

        Paper paper = new Paper();
        paper.setTitle(request.getTitle().trim());
        paper.setSubjectId(subjectId);
        paper.setDuration(normalizeDuration(request.getDuration()));
        paper.setStrategy(JsonUtil.toJson(rules));
        paper.setCreatorId(SecurityUtils.currentId());
        paper.setStatus(1);

        List<PaperQuestion> links = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        Set<Long> pickedIds = new HashSet<>();
        BigDecimal sum = BigDecimal.ZERO;
        for (AutoPaperRequest.Rule rule : rules) {
            String type = QuestionService.normalizeType(rule.getType());
            if (type == null) {
                warnings.add("组卷规则中的题型无法识别：" + rule.getType());
                continue;
            }
            int need = rule.getCount() == null ? 0 : rule.getCount();
            if (need <= 0) {
                continue;
            }
            LambdaQueryWrapper<Question> wrapper = new LambdaQueryWrapper<Question>()
                    .eq(Question::getSubjectId, subjectId)
                    .eq(Question::getType, type)
                    .eq(Question::getStatus, 1)
                    .in(!kpIds.isEmpty(), Question::getKpId, kpIds);
            if (!pickedIds.isEmpty()) {
                wrapper.notIn(Question::getId, pickedIds);
            }
            List<Question> pool = questionMapper.selectList(wrapper);
            Collections.shuffle(pool, random);
            // 稳定排序：同一使用次数内保留打乱后的随机顺序，整体按使用次数从少到多。
            pool.sort(Comparator.comparingInt((Question question) ->
                    question.getUsedCount() == null ? 0 : question.getUsedCount()));
            int take = Math.min(need, pool.size());
            for (int i = 0; i < take; i++) {
                Question question = pool.get(i);
                BigDecimal assigned = rule.getScore() != null ? rule.getScore() : question.getScore();
                if (assigned == null) {
                    assigned = BigDecimal.valueOf(2);
                }
                if (assigned.compareTo(BigDecimal.ZERO) < 0) {
                    throw new BizException("题目分值不能为负数");
                }
                PaperQuestion link = new PaperQuestion();
                link.setQuestionId(question.getId());
                link.setScore(assigned);
                link.setSort(links.size() + 1);
                links.add(link);
                pickedIds.add(question.getId());
                sum = sum.add(assigned);
            }
            if (take < need) {
                warnings.add(QuestionService.typeName(type) + "题量不足：需要 " + need
                        + " 题，实际抽取 " + take + " 题");
            }
        }

        paper.setQuestionCount(links.size());
        paper.setTotalScore(resolveTotalScore(request.getTotalScore(), sum));
        paperMapper.insert(paper);
        for (PaperQuestion link : links) {
            link.setPaperId(paper.getId());
            paperQuestionMapper.insert(link);
        }
        if (!pickedIds.isEmpty()) {
            // 直接对列自增，避免并发组卷时“读-改-写”丢计数。
            questionMapper.update(null, new LambdaUpdateWrapper<Question>()
                    .in(Question::getId, pickedIds)
                    .setSql("used_count = used_count + 1"));
        }
        PaperVO vo = detail(paper.getId());
        vo.setWarnings(warnings);
        return vo;
    }

    /**
     * 删除试卷。考试引用时直接拒绝，否则清理试卷题目关系后物理删除。
     */
    @Transactional
    public void delete(Long id) {
        Paper paper = paperMapper.selectById(id);
        if (paper == null) {
            throw new BizException("试卷不存在");
        }
        Long references = examMapper.selectCount(new LambdaQueryWrapper<Exam>()
                .eq(Exam::getPaperId, id));
        if (references != null && references > 0) {
            throw new BizException("该试卷已被考试引用，不能删除");
        }
        paperQuestionMapper.delete(new LambdaQueryWrapper<PaperQuestion>()
                .eq(PaperQuestion::getPaperId, id));
        paperMapper.deleteById(id);
    }

    private PaperVO toVO(Paper paper, Map<Long, String> subjectNames, Map<Long, String> creatorNames) {
        PaperVO vo = new PaperVO();
        vo.setId(paper.getId());
        vo.setTitle(paper.getTitle());
        vo.setSubjectId(paper.getSubjectId());
        vo.setSubjectName(subjectNames.get(paper.getSubjectId()));
        vo.setTotalScore(paper.getTotalScore());
        vo.setDuration(paper.getDuration());
        vo.setQuestionCount(paper.getQuestionCount());
        vo.setCreatorName(creatorNames.get(paper.getCreatorId()));
        vo.setCreatedAt(paper.getCreatedAt());
        return vo;
    }

    private Long requireSubject(Long subjectId) {
        if (subjectId == null) {
            throw new BizException("请选择科目");
        }
        if (subjectMapper.selectById(subjectId) == null) {
            throw new BizException("科目不存在");
        }
        return subjectId;
    }

    private int normalizeDuration(Integer duration) {
        return duration == null || duration <= 0 ? 90 : duration;
    }

    private BigDecimal resolveTotalScore(BigDecimal requested, BigDecimal sum) {
        return requested != null && requested.compareTo(BigDecimal.ZERO) > 0 ? requested : sum;
    }

    private Map<Long, String> subjectNameMap(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, String> names = new HashMap<>();
        for (Subject subject : subjectMapper.selectBatchIds(ids)) {
            names.put(subject.getId(), subject.getName());
        }
        return names;
    }

    private Map<Long, String> creatorNameMap(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, String> names = new HashMap<>();
        for (SysUser user : sysUserMapper.selectBatchIds(ids)) {
            names.put(user.getId(), StringUtils.hasText(user.getRealName())
                    ? user.getRealName() : user.getUsername());
        }
        return names;
    }
}
