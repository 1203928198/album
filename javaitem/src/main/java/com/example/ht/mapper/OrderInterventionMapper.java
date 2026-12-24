package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.OrderIntervention;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 订单平台介入 Mapper
 *
 * @author ysg
 * @date 2025-11-30
 */
@Mapper
public interface OrderInterventionMapper extends BaseMapper<OrderIntervention> {

    /**
     * 根据介入编号查询
     *
     * @param interventionNo 介入编号
     * @return 介入记录
     */
    @Select("SELECT * FROM order_intervention WHERE intervention_no = #{interventionNo}")
    OrderIntervention selectByInterventionNo(@Param("interventionNo") String interventionNo);

    /**
     * 根据订单号查询最新的介入记录
     *
     * @param orderNo 订单号
     * @return 介入记录
     */
    @Select("SELECT * FROM order_intervention WHERE order_no = #{orderNo} ORDER BY create_time DESC LIMIT 1")
    OrderIntervention selectLatestByOrderNo(@Param("orderNo") String orderNo);

    /**
     * 查询待处理的介入列表（管理员）
     *
     * @param status 状态
     * @param offset 偏移量
     * @param limit 数量
     * @return 介入列表
     */
    @Select("SELECT * FROM order_intervention WHERE status = #{status} ORDER BY create_time ASC LIMIT #{offset}, #{limit}")
    List<OrderIntervention> selectPendingList(@Param("status") Integer status,
                                              @Param("offset") Integer offset,
                                              @Param("limit") Integer limit);
}
