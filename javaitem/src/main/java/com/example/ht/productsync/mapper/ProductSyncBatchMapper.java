package com.example.ht.productsync.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.productsync.entity.ProductSyncBatch;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

@Mapper
public interface ProductSyncBatchMapper extends BaseMapper<ProductSyncBatch> {

    /**
     * 按任务状态统计（serviceId 为 null 时统计全部）
     */
    @Select("<script>" +
            "SELECT COUNT(*) FROM product_sync_batch " +
            "WHERE batch_status = #{status} " +
            "<if test='serviceId != null'> AND service_id = #{serviceId} </if>" +
            "<if test='start != null'> AND start_time &gt;= #{start} </if>" +
            "<if test='end != null'> AND start_time &lt;= #{end} </if>" +
            "</script>")
    long countByStatus(@Param("serviceId") Long serviceId,
                       @Param("status") String status,
                       @Param("start") LocalDateTime start,
                       @Param("end") LocalDateTime end);
}
