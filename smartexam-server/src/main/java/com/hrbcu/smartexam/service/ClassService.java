package com.hrbcu.smartexam.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hrbcu.smartexam.common.BizException;
import com.hrbcu.smartexam.dto.ClassVO;
import com.hrbcu.smartexam.dto.UserVO;
import com.hrbcu.smartexam.entity.ClassStudent;
import com.hrbcu.smartexam.entity.Exam;
import com.hrbcu.smartexam.entity.SysClass;
import com.hrbcu.smartexam.entity.SysUser;
import com.hrbcu.smartexam.mapper.ClassStudentMapper;
import com.hrbcu.smartexam.mapper.ExamMapper;
import com.hrbcu.smartexam.mapper.SysClassMapper;
import com.hrbcu.smartexam.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 班级管理服务。
 */
@Service
@RequiredArgsConstructor
public class ClassService {

    private final SysClassMapper classMapper;
    private final ClassStudentMapper classStudentMapper;
    private final SysUserMapper userMapper;
    private final ExamMapper examMapper;

    public List<ClassVO> list() {
        List<SysClass> classes = classMapper.selectList(new LambdaQueryWrapper<SysClass>()
                .orderByAsc(SysClass::getId));
        Map<Long, String> teacherNames = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                        .eq(SysUser::getRole, "TEACHER")).stream()
                .collect(Collectors.toMap(SysUser::getId, SysUser::getRealName, (a, b) -> a));
        List<ClassStudent> relations = classStudentMapper.selectList(null);
        Map<Long, Long> counts = relations.stream()
                .collect(Collectors.groupingBy(ClassStudent::getClassId, Collectors.counting()));
        return classes.stream().map(c -> {
            ClassVO vo = new ClassVO();
            vo.setId(c.getId());
            vo.setName(c.getName());
            vo.setGrade(c.getGrade());
            vo.setMajor(c.getMajor());
            vo.setTeacherId(c.getTeacherId());
            vo.setTeacherName(c.getTeacherId() == null ? null : teacherNames.get(c.getTeacherId()));
            vo.setStudentCount(counts.getOrDefault(c.getId(), 0L).intValue());
            return vo;
        }).collect(Collectors.toList());
    }

    public void save(SysClass form) {
        if (form.getId() == null) {
            Long exists = classMapper.selectCount(new LambdaQueryWrapper<SysClass>()
                    .eq(SysClass::getName, form.getName()));
            if (exists > 0) {
                throw new BizException("班级名称已存在");
            }
            classMapper.insert(form);
        } else {
            classMapper.updateById(form);
        }
    }

    @Transactional
    public void delete(Long id) {
        Long exams = examMapper.selectCount(new LambdaQueryWrapper<Exam>().eq(Exam::getClassId, id));
        if (exams > 0) {
            throw new BizException("该班级已安排考试，请先删除相关考试");
        }
        classStudentMapper.delete(new LambdaQueryWrapper<ClassStudent>().eq(ClassStudent::getClassId, id));
        classMapper.deleteById(id);
    }

    public List<UserVO> students(Long classId) {
        List<Long> ids = classStudentMapper.selectList(new LambdaQueryWrapper<ClassStudent>()
                        .eq(ClassStudent::getClassId, classId)).stream()
                .map(ClassStudent::getStudentId).collect(Collectors.toList());
        if (ids.isEmpty()) {
            return List.of();
        }
        SysClass clazz = classMapper.selectById(classId);
        return userMapper.selectBatchIds(ids).stream().map(u -> {
            UserVO vo = UserVO.from(u);
            vo.setClassId(classId);
            vo.setClassName(clazz == null ? null : clazz.getName());
            return vo;
        }).collect(Collectors.toList());
    }

    @Transactional
    public int addStudents(Long classId, List<Long> studentIds) {
        if (studentIds == null || studentIds.isEmpty()) {
            return 0;
        }
        int added = 0;
        for (Long sid : studentIds) {
            Long exists = classStudentMapper.selectCount(new LambdaQueryWrapper<ClassStudent>()
                    .eq(ClassStudent::getClassId, classId)
                    .eq(ClassStudent::getStudentId, sid));
            if (exists > 0) {
                continue;
            }
            ClassStudent cs = new ClassStudent();
            cs.setClassId(classId);
            cs.setStudentId(sid);
            classStudentMapper.insert(cs);
            added++;
        }
        return added;
    }

    public void removeStudent(Long classId, Long studentId) {
        classStudentMapper.delete(new LambdaQueryWrapper<ClassStudent>()
                .eq(ClassStudent::getClassId, classId)
                .eq(ClassStudent::getStudentId, studentId));
    }
}
