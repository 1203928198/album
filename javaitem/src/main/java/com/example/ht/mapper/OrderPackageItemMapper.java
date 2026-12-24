package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.OrderPackageItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface OrderPackageItemMapper extends BaseMapper<OrderPackageItem> {
    @Select("SELECT * FROM order_package_item WHERE package_id = #{packageId} AND deleted = 0 ORDER BY id ASC")
    List<OrderPackageItem> selectByPackageId(Long packageId);
}

