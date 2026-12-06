package com.hrbcu.smartexam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hrbcu.smartexam.entity.ExamRecord;
import org.apache.ibatis.annotations.Mapper;

/** 考试记录数据访问接口。 */
@Mapper
public interface ExamRecordMapper extends BaseMapper<ExamRecord> {
}
