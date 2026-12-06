package com.hrbcu.smartexam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hrbcu.smartexam.entity.LlmTask;
import org.apache.ibatis.annotations.Mapper;

/** 大模型调用记录数据访问接口。 */
@Mapper
public interface LlmTaskMapper extends BaseMapper<LlmTask> {
}
