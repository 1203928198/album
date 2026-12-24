package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.UserAddress;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface UserAddressMapper extends BaseMapper<UserAddress> {
    @Select("select * from sys_user_address where user_id = #{userId} and deleted = 0 order by is_default desc, update_time desc")
    List<UserAddress> findByUserId(Long userId);
}

