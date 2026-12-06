package com.hrbcu.smartexam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hrbcu.smartexam.entity.Paper;
import org.apache.ibatis.annotations.Mapper;

/** 试卷数据访问接口。 */
@Mapper
public interface PaperMapper extends BaseMapper<Paper> {
}
