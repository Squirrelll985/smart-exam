package com.hrbcu.smartexam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hrbcu.smartexam.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;

/** 系统用户数据访问接口。 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {
}
