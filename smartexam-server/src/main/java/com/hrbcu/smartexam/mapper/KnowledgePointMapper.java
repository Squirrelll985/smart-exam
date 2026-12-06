package com.hrbcu.smartexam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hrbcu.smartexam.entity.KnowledgePoint;
import org.apache.ibatis.annotations.Mapper;

/** 知识点数据访问接口。 */
@Mapper
public interface KnowledgePointMapper extends BaseMapper<KnowledgePoint> {
}
