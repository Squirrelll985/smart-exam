package com.hrbcu.smartexam.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 科目实体，对应表 subject。
 */
@Data
@TableName("subject")
public class Subject {

    @TableId(type = IdType.AUTO)
    /** 主键 */
    private Long id;

    /** 科目名称 */
    private String name;

    /** 科目编码 */
    private String code;

    /** 说明 */
    private String description;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
