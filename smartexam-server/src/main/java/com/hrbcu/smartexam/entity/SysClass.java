package com.hrbcu.smartexam.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 班级实体，对应表 sys_class。
 */
@Data
@TableName("sys_class")
public class SysClass {

    @TableId(type = IdType.AUTO)
    /** 主键 */
    private Long id;

    /** 班级名称 */
    private String name;

    /** 年级 */
    private String grade;

    /** 专业 */
    private String major;

    /** 任课教师 */
    private Long teacherId;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
