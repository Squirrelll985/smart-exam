package com.hrbcu.smartexam.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hrbcu.smartexam.common.BizException;
import com.hrbcu.smartexam.common.PageResult;
import com.hrbcu.smartexam.dto.UserForm;
import com.hrbcu.smartexam.dto.UserVO;
import com.hrbcu.smartexam.entity.ClassStudent;
import com.hrbcu.smartexam.entity.SysClass;
import com.hrbcu.smartexam.entity.SysUser;
import com.hrbcu.smartexam.mapper.ClassStudentMapper;
import com.hrbcu.smartexam.mapper.SysClassMapper;
import com.hrbcu.smartexam.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 用户管理服务，同时维护学生与班级的归属关系。
 */
@Service
@RequiredArgsConstructor
public class UserService {

    private static final String DEFAULT_PASSWORD = "123456";

    private final SysUserMapper userMapper;
    private final SysClassMapper classMapper;
    private final ClassStudentMapper classStudentMapper;
    private final PasswordEncoder passwordEncoder;

    public PageResult<UserVO> page(String role, String keyword, long page, long size) {
        LambdaQueryWrapper<SysUser> qw = new LambdaQueryWrapper<SysUser>()
                .eq(role != null && !role.isBlank(), SysUser::getRole, role)
                .and(keyword != null && !keyword.isBlank(), w -> w
                        .like(SysUser::getRealName, keyword)
                        .or().like(SysUser::getUsername, keyword))
                .orderByAsc(SysUser::getId);
        Page<SysUser> result = userMapper.selectPage(new Page<>(page, size), qw);
        List<UserVO> list = result.getRecords().stream().map(UserVO::from).collect(Collectors.toList());
        fillClass(list);
        return PageResult.of(list, result.getTotal(), page, size);
    }

    /** 批量补充学生所属班级信息，避免逐条查询。 */
    private void fillClass(List<UserVO> users) {
        List<Long> studentIds = users.stream()
                .filter(u -> "STUDENT".equals(u.getRole()))
                .map(UserVO::getId).collect(Collectors.toList());
        if (studentIds.isEmpty()) {
            return;
        }
        Map<Long, Long> studentClass = classStudentMapper.selectList(new LambdaQueryWrapper<ClassStudent>()
                        .in(ClassStudent::getStudentId, studentIds)).stream()
                .collect(Collectors.toMap(ClassStudent::getStudentId, ClassStudent::getClassId, (a, b) -> a));
        Map<Long, String> classNames = classMapper.selectList(null).stream()
                .collect(Collectors.toMap(SysClass::getId, SysClass::getName, (a, b) -> a));
        users.forEach(u -> {
            Long classId = studentClass.get(u.getId());
            if (classId != null) {
                u.setClassId(classId);
                u.setClassName(classNames.get(classId));
            }
        });
    }

    public List<UserVO> options(String role) {
        return userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                        .eq(role != null && !role.isBlank(), SysUser::getRole, role)
                        .eq(SysUser::getStatus, 1)
                        .orderByAsc(SysUser::getId)).stream()
                .map(UserVO::from).collect(Collectors.toList());
    }

    @Transactional
    public UserVO create(UserForm form) {
        Long exists = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, form.getUsername().trim()));
        if (exists > 0) {
            throw new BizException("账号 " + form.getUsername() + " 已存在");
        }
        SysUser user = new SysUser();
        user.setUsername(form.getUsername().trim());
        user.setRealName(form.getRealName().trim());
        user.setRole(form.getRole() == null ? "STUDENT" : form.getRole());
        user.setEmail(form.getEmail());
        user.setPhone(form.getPhone());
        user.setStatus(form.getStatus() == null ? 1 : form.getStatus());
        String pwd = form.getPassword() == null || form.getPassword().isBlank()
                ? DEFAULT_PASSWORD : form.getPassword();
        user.setPassword(passwordEncoder.encode(pwd));
        userMapper.insert(user);
        bindClass(user.getId(), user.getRole(), form.getClassId());
        return UserVO.from(user);
    }

    @Transactional
    public void update(Long id, UserForm form) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        SysUser patch = new SysUser();
        patch.setId(id);
        patch.setRealName(form.getRealName());
        patch.setEmail(form.getEmail());
        patch.setPhone(form.getPhone());
        if (form.getStatus() != null) {
            patch.setStatus(form.getStatus());
        }
        userMapper.updateById(patch);
        bindClass(id, user.getRole(), form.getClassId());
    }

    /** 学生班级为唯一归属，重新分配时先清空原关系。 */
    private void bindClass(Long userId, String role, Long classId) {
        if (!"STUDENT".equals(role)) {
            return;
        }
        classStudentMapper.delete(new LambdaQueryWrapper<ClassStudent>()
                .eq(ClassStudent::getStudentId, userId));
        if (classId != null) {
            ClassStudent cs = new ClassStudent();
            cs.setClassId(classId);
            cs.setStudentId(userId);
            classStudentMapper.insert(cs);
        }
    }

    @Transactional
    public void delete(Long id, Long currentUserId) {
        if (id.equals(currentUserId)) {
            throw new BizException("不能删除当前登录账号");
        }
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            return;
        }
        classStudentMapper.delete(new LambdaQueryWrapper<ClassStudent>()
                .eq(ClassStudent::getStudentId, id));
        userMapper.deleteById(id);
    }

    public String resetPassword(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        SysUser patch = new SysUser();
        patch.setId(id);
        patch.setPassword(passwordEncoder.encode(DEFAULT_PASSWORD));
        userMapper.updateById(patch);
        return DEFAULT_PASSWORD;
    }

    /** 查询账号所属班级，供考试校验使用。 */
    public Long classIdOf(Long studentId) {
        ClassStudent cs = classStudentMapper.selectOne(new LambdaQueryWrapper<ClassStudent>()
                .eq(ClassStudent::getStudentId, studentId).last("limit 1"));
        return cs == null ? null : cs.getClassId();
    }

    public Map<Long, String> nameMap(List<Long> ids) {
        Map<Long, String> map = new HashMap<>();
        if (ids == null || ids.isEmpty()) {
            return map;
        }
        userMapper.selectBatchIds(ids).forEach(u -> map.put(u.getId(), u.getRealName()));
        return map;
    }
}
