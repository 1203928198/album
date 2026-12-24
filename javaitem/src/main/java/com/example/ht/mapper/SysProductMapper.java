package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.SysProduct;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SysProductMapper extends BaseMapper<SysProduct> {

    /**
     * 批量插入商品（多值INSERT，比 saveBatch 逐条INSERT 快数倍）
     * 插入后需通过 product_old_id 查询获取自增 id
     */
    int insertBatchSomeColumn(@Param("list") List<SysProduct> list);
}
