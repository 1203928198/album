package com.example.ht.service;

import com.example.ht.dto.Kuaidi100PickupRequest;
import com.example.ht.dto.Kuaidi100QueryDTO;

import java.util.Map;

/**
 * 物流服务接口
 *
 * @author ht
 * @since 2024-01-01
 */
public interface LogisticsService {

    /**
     * 查询物流信息
     *
     * @param orderNo 订单号
     * @return 物流信息
     */
    Kuaidi100QueryDTO queryLogistics(String orderNo);

    /**
     * 根据快递公司和单号查询物流信息
     *
     * @param company 快递公司编码
     * @param trackingNo 快递单号
     * @return 物流信息
     */
    Kuaidi100QueryDTO queryLogisticsByCompanyAndNo(String company, String trackingNo);

    /**
     * 上门取件（寄件）
     */
    Map<String, Object> createPickupOrder(Kuaidi100PickupRequest request);

    /**
     * 退货取件
     */
    Map<String, Object> createReturnPickup(Kuaidi100PickupRequest request);
}




