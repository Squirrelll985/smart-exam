package com.hrbcu.smartexam.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hrbcu.smartexam.common.BizException;
import com.hrbcu.smartexam.dto.KnowledgePointVO;
import com.hrbcu.smartexam.entity.KnowledgePoint;
import com.hrbcu.smartexam.entity.Question;
import com.hrbcu.smartexam.entity.Subject;
import com.hrbcu.smartexam.mapper.KnowledgePointMapper;
import com.hrbcu.smartexam.mapper.QuestionMapper;
import com.hrbcu.smartexam.mapper.SubjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 科目与知识点维护。
 */
@Service
@RequiredArgsConstructor
public class SubjectService {

    private final SubjectMapper subjectMapper;
    private final KnowledgePointMapper kpMapper;
    private final QuestionMapper questionMapper;

    public List<Map<String, Object>> list() {
        List<Subject> subjects = subjectMapper.selectList(new LambdaQueryWrapper<Subject>()
                .orderByAsc(Subject::getId));
        Map<Long, Long> questionCounts = questionMapper.selectList(null).stream()
                .collect(Collectors.groupingBy(Question::getSubjectId, Collectors.counting()));
        return subjects.stream().map(s -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", s.getId());
            m.put("name", s.getName());
            m.put("code", s.getCode());
            m.put("description", s.getDescription());
            m.put("questionCount", questionCounts.getOrDefault(s.getId(), 0L).intValue());
            return m;
        }).collect(Collectors.toList());
    }

    public List<KnowledgePointVO> knowledgePoints(Long subjectId) {
        List<KnowledgePoint> points = kpMapper.selectList(new LambdaQueryWrapper<KnowledgePoint>()
                .eq(subjectId != null, KnowledgePoint::getSubjectId, subjectId)
                .orderByAsc(KnowledgePoint::getId));
        Map<Long, Long> counts = questionMapper.selectList(new LambdaQueryWrapper<Question>()
                        .eq(subjectId != null, Question::getSubjectId, subjectId)).stream()
                .filter(q -> q.getKpId() != null)
                .collect(Collectors.groupingBy(Question::getKpId, Collectors.counting()));
        return points.stream().map(p -> {
            KnowledgePointVO vo = new KnowledgePointVO();
            vo.setId(p.getId());
            vo.setSubjectId(p.getSubjectId());
            vo.setName(p.getName());
            vo.setParentId(p.getParentId());
            vo.setWeight(p.getWeight());
            vo.setQuestionCount(counts.getOrDefault(p.getId(), 0L).intValue());
            return vo;
        }).collect(Collectors.toList());
    }

    public KnowledgePoint saveKnowledgePoint(KnowledgePoint form) {
        if (form.getName() == null || form.getName().isBlank()) {
            throw new BizException("知识点名称不能为空");
        }
        if (form.getWeight() == null) {
            form.setWeight(BigDecimal.ONE);
        }
        if (form.getParentId() == null) {
            form.setParentId(0L);
        }
        if (form.getId() == null) {
            kpMapper.insert(form);
        } else {
            kpMapper.updateById(form);
        }
        return form;
    }

    public void deleteKnowledgePoint(Long id) {
        Long used = questionMapper.selectCount(new LambdaQueryWrapper<Question>()
                .eq(Question::getKpId, id));
        if (used > 0) {
            throw new BizException("该知识点下已有 " + used + " 道题目，不能删除");
        }
        kpMapper.deleteById(id);
    }

    public Subject saveSubject(Subject form) {
        if (form.getId() == null) {
            subjectMapper.insert(form);
        } else {
            subjectMapper.updateById(form);
        }
        return form;
    }
}
