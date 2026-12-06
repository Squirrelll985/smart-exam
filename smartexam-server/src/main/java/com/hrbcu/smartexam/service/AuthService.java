package com.hrbcu.smartexam.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hrbcu.smartexam.common.BizException;
import com.hrbcu.smartexam.dto.LoginRequest;
import com.hrbcu.smartexam.dto.LoginResponse;
import com.hrbcu.smartexam.dto.UserVO;
import com.hrbcu.smartexam.entity.SysUser;
import com.hrbcu.smartexam.mapper.SysUserMapper;
import com.hrbcu.smartexam.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 登录认证服务。密码使用 BCrypt 校验，登录成功签发 JWT。
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public LoginResponse login(LoginRequest request) {
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, request.getUsername().trim()));
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BizException(401, "账号或密码不正确");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BizException(403, "该账号已被停用，请联系管理员");
        }
        SysUser patch = new SysUser();
        patch.setId(user.getId());
        patch.setLastLogin(LocalDateTime.now());
        userMapper.updateById(patch);

        String token = jwtUtil.create(user.getId(), user.getUsername(), user.getRealName(), user.getRole());
        return new LoginResponse(token, "Bearer", jwtUtil.getExpireSeconds(), UserVO.from(user));
    }

    public UserVO me(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(401, "账号不存在");
        }
        return UserVO.from(user);
    }

    public void changePassword(Long userId, String oldPassword, String newPassword) {
        if (newPassword == null || newPassword.length() < 6) {
            throw new BizException("新密码长度不能少于 6 位");
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException("账号不存在");
        }
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new BizException("原密码不正确");
        }
        SysUser patch = new SysUser();
        patch.setId(userId);
        patch.setPassword(passwordEncoder.encode(newPassword));
        userMapper.updateById(patch);
    }
}
