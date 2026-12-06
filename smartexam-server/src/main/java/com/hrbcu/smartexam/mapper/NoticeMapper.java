package com.hrbcu.smartexam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hrbcu.smartexam.entity.Notice;
import org.apache.ibatis.annotations.Mapper;

/** 公告数据访问接口。 */
@Mapper
public interface NoticeMapper extends BaseMapper<Notice> {
}
