package com.hrbcu.smartexam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hrbcu.smartexam.entity.Question;
import org.apache.ibatis.annotations.Mapper;

/** 题目数据访问接口。 */
@Mapper
public interface QuestionMapper extends BaseMapper<Question> {
}
