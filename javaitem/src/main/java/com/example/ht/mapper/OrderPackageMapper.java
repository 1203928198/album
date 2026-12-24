package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.OrderPackage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface OrderPackageMapper extends BaseMapper<OrderPackage> {
    @Select("SELECT * FROM order_package WHERE order_no = #{orderNo} AND deleted = 0 ORDER BY id ASC")
    List<OrderPackage> selectByOrderNo(String orderNo);
}

