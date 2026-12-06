package com.hrbcu.smartexam.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 用户新增与修改表单。
 */
@Data
public class UserForm {

    private Long id;

    @NotBlank(message = "账号不能为空")
    private String username;

    @NotBlank(message = "姓名不能为空")
    private String realName;

    private String role = "STUDENT";
    private String email;
    private String phone;
    private String password;
    private Integer status;
    private Long classId;
}
