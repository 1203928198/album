package com.example.ht.membership.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.membership.entity.AgentPurchaseRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 代理商购买记录 Mapper 接口
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Mapper
public interface AgentPurchaseRecordMapper extends BaseMapper<AgentPurchaseRecord> {

    /**
     * 根据用户ID查询购买记录列表
     *
     * @param userId 用户ID
     * @return 购买记录列表
     * @author BlackJack
     * @date 2026-01-12
     */
    @Select("SELECT * FROM agent_purchase_record WHERE user_id = #{userId} ORDER BY create_time DESC")
    List<AgentPurchaseRecord> selectByUserId(@Param("userId") Long userId);

    /**
     * 根据订单号查询购买记录
     *
     * @param orderNo 订单号
     * @return 购买记录
     * @author BlackJack
     * @date 2026-01-12
     */
    @Select("SELECT * FROM agent_purchase_record WHERE order_no = #{orderNo}")
    AgentPurchaseRecord selectByOrderNo(@Param("orderNo") String orderNo);

    /**
     * 根据用户ID和购买类型查询购买记录列表
     *
     * @param userId 用户ID
     * @param purchaseType 购买类型：1-购买代理商资格，2-批发购买卡密
     * @return 购买记录列表
     * @author BlackJack
     * @date 2026-01-12
     */
    @Select("SELECT * FROM agent_purchase_record WHERE user_id = #{userId} AND purchase_type = #{purchaseType} ORDER BY create_time DESC")
    List<AgentPurchaseRecord> selectByUserIdAndType(@Param("userId") Long userId, @Param("purchaseType") Integer purchaseType);
}
