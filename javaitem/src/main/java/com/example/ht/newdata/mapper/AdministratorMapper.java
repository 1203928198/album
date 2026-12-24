package com.example.ht.newdata.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.newdata.entity.Administrator;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface AdministratorMapper extends BaseMapper<Administrator> {
    @Select("select * from admin_user where user_name = #{username}")
    Administrator findByUsername(String username);
    
    @Select("select * from admin_user where phone = #{phone}")
    Administrator findByPhone(String phone);
    
    @Select("select * from admin_user where status = #{status} order by create_time desc")
    List<Administrator> findByStatus(Integer status);
}