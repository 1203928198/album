package com.example.ht.customertag.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.customertag.entity.CustomerTag;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 客户标签Mapper接口
 */
@Mapper
public interface CustomerTagMapper extends BaseMapper<CustomerTag> {
    
    /**
     * 根据用户ID查询标签列表
     */
    @Select("SELECT * FROM customer_tag WHERE user_id = #{userId} AND deleted = 0 ORDER BY create_time DESC")
    List<CustomerTag> selectByUserId(@Param("userId") Long userId);
}



