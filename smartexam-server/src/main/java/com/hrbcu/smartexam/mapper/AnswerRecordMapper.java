package com.hrbcu.smartexam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hrbcu.smartexam.entity.AnswerRecord;
import org.apache.ibatis.annotations.Mapper;

/** 作答明细数据访问接口。 */
@Mapper
public interface AnswerRecordMapper extends BaseMapper<AnswerRecord> {
}
