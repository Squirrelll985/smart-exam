package com.hrbcu.smartexam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hrbcu.smartexam.entity.ClassStudent;
import org.apache.ibatis.annotations.Mapper;

/** 班级学生关系数据访问接口。 */
@Mapper
public interface ClassStudentMapper extends BaseMapper<ClassStudent> {
}
