package com.example.ht.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.product.entity.ProductParseResult;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 商品解析结果 Mapper
 *
 * @author ysg
 * @date 2025-11-30
 */
@Mapper
public interface ProductParseResultMapper extends BaseMapper<ProductParseResult> {

    /**
     * 根据任务ID查询所有解析结果
     *
     * @param taskId 任务ID
     * @return 解析结果列表
     */
    @Select("SELECT * FROM product_parse_result WHERE task_id = #{taskId} ORDER BY id ASC")
    List<ProductParseResult> selectByTaskId(@Param("taskId") Long taskId);

    /**
     * 根据任务ID统计成功和失败数量
     *
     * @param taskId 任务ID
     * @return Map包含successCount和failedCount
     */
    @Select("SELECT " +
            "SUM(CASE WHEN sync_status = 2 THEN 1 ELSE 0 END) as successCount, " +
            "SUM(CASE WHEN sync_status = 3 THEN 1 ELSE 0 END) as failedCount " +
            "FROM product_parse_result WHERE task_id = #{taskId}")
    java.util.Map<String, Object> countByTaskId(@Param("taskId") Long taskId);
}
