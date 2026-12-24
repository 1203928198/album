package com.example.ht.product.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.product.entity.ProductDocIndex;

@Mapper
public interface ProductDocIndexMapper extends BaseMapper<ProductDocIndex> {

    int insertBatch(@Param("list") List<ProductDocIndex> list);

    @Update("UPDATE sys_product_doc_index SET product_status = #{status}, update_time = NOW() WHERE product_id = #{productId}")
    int updateStatusByProductId(@Param("productId") Long productId, @Param("status") Integer status);
    
    int batchUpdateStatusByProductIds(@Param("ids") List<Long> productIds, @Param("status") Integer status, @Param("updateTime") LocalDateTime updateTime);
    
    int countDistinctByProductIds(@Param("ids") List<Long> productIds);
}
