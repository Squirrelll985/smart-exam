package com.hrbcu.smartexam.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统用户实体，对应表 sys_user。
 */
@Data
@TableName("sys_user")
public class SysUser {

    @TableId(type = IdType.AUTO)
    /** 主键 */
    private Long id;

    /** 登录账号 */
    private String username;

    /** 密码密文 */
    private String password;

    /** 姓名 */
    private String realName;

    /** 角色 */
    private String role;

    /** 邮箱 */
    private String email;

    /** 手机号 */
    private String phone;

    /** 状态 */
    private Integer status;

    /** 最近登录 */
    private LocalDateTime lastLogin;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;
}
