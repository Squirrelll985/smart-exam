package com.hrbcu.smartexam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hrbcu.smartexam.entity.Exam;
import org.apache.ibatis.annotations.Mapper;

/** 考试数据访问接口。 */
@Mapper
public interface ExamMapper extends BaseMapper<Exam> {
}
