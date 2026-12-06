package com.hrbcu.smartexam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hrbcu.smartexam.entity.PaperQuestion;
import org.apache.ibatis.annotations.Mapper;

/** 试卷题目数据访问接口。 */
@Mapper
public interface PaperQuestionMapper extends BaseMapper<PaperQuestion> {
}
