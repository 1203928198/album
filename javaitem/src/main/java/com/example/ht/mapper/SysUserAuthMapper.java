package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.SysUserAuth;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface SysUserAuthMapper extends BaseMapper<SysUserAuth> {

    @Select("SELECT * FROM sys_user_auth WHERE user_id = #{userId} AND auth_status = 1 ORDER BY auth_time DESC, id DESC LIMIT 1")
    SysUserAuth selectLatestPassed(@Param("userId") Long userId);
}

