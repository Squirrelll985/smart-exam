package com.hrbcu.smartexam.dto;

import lombok.Data;

/**
 * 班级视图对象。
 */
@Data
public class ClassVO {

    private Long id;
    private String name;
    private String grade;
    private String major;
    private Long teacherId;
    private String teacherName;
    private Integer studentCount;
}
