package com.hrbcu.smartexam.dto;

import com.hrbcu.smartexam.entity.SysUser;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户视图对象，不包含密码字段。
 */
@Data
public class UserVO {

    private Long id;
    private String username;
    private String realName;
    private String role;
    private String roleName;
    private String email;
    private String phone;
    private Integer status;
    private LocalDateTime lastLogin;
    private LocalDateTime createdAt;
    private Long classId;
    private String className;

    public static UserVO from(SysUser user) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setRole(user.getRole());
        vo.setRoleName(switch (user.getRole()) {
            case "ADMIN" -> "管理员";
            case "TEACHER" -> "教师";
            default -> "学生";
        });
        vo.setEmail(user.getEmail());
        vo.setPhone(user.getPhone());
        vo.setStatus(user.getStatus());
        vo.setLastLogin(user.getLastLogin());
        vo.setCreatedAt(user.getCreatedAt());
        return vo;
    }
}
