package com.hrbcu.smartexam.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 班级学生关系实体，对应表 class_student。
 */
@Data
@TableName("class_student")
public class ClassStudent {

    @TableId(type = IdType.AUTO)
    /** 主键 */
    private Long id;

    /** 班级 */
    private Long classId;

    /** 学生 */
    private Long studentId;

    /** 加入时间 */
    private LocalDateTime joinedAt;
}
