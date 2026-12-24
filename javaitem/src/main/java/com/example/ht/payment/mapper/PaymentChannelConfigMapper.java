package com.example.ht.payment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.payment.entity.PaymentChannelConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 支付渠道配置数据访问层接口
 * 
 * @author ht
 * @since 2024-01-01
 */
@Mapper
public interface PaymentChannelConfigMapper extends BaseMapper<PaymentChannelConfig> {

    /**
     * 根据渠道编码查询配置
     */
    @Select("SELECT * FROM payment_channel_config WHERE channel_code = #{channelCode}")
    PaymentChannelConfig selectByChannelCode(@Param("channelCode") String channelCode);

    /**
     * 查询启用的支付渠道列表
     */
    @Select("SELECT * FROM payment_channel_config WHERE is_enabled = 1 ORDER BY sort_order ASC")
    List<PaymentChannelConfig> selectEnabledChannels();

    /**
     * 根据商户号查询配置
     */
    @Select("SELECT * FROM payment_channel_config WHERE merchant_no = #{merchantNo}")
    List<PaymentChannelConfig> selectByMerchantNo(@Param("merchantNo") String merchantNo);
}