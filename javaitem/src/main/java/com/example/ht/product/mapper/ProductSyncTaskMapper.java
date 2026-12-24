package com.example.ht.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.product.entity.ProductSyncTask;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 商品同步任务 Mapper
 *
 * @author ysg
 * @date 2025-11-30
 */
@Mapper
public interface ProductSyncTaskMapper extends BaseMapper<ProductSyncTask> {

    /**
     * 更新任务统计数据
     *
     * @param taskId 任务ID
     * @param successCount 成功数量
     * @param failedCount 失败数量
     * @param status 任务状态
     * @return 影响行数
     */
    @Update("UPDATE product_sync_task SET " +
            "success_count = #{successCount}, " +
            "failed_count = #{failedCount}, " +
            "status = #{status}, " +
            "update_time = NOW() " +
            "WHERE id = #{taskId}")
    int updateTaskStats(@Param("taskId") Long taskId,
                       @Param("successCount") Integer successCount,
                       @Param("failedCount") Integer failedCount,
                       @Param("status") Integer status);
}
