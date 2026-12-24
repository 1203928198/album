package com.example.ht.order.service;

import cn.hutool.json.JSONObject;
import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.dto.OrderCreateDTO;
import com.example.ht.dto.OrderCreateResponseDTO;
import com.example.ht.dto.OrderDetailDTO;
import com.example.ht.dto.OrderListQueryDTO;
import com.example.ht.dto.OrderRefundDTO;
import com.example.ht.entity.OrderInfo;

/**
 * 小程序订单Service接口
 * 提供小程序用户端的订单业务逻辑
 *
 * @author ht
 * @since 2024-01-01
 */
public interface MiniAppOrderService {

    /**
     * 验证订单
     * 
     * @param dto 订单创建DTO
     * @return 验证结果
     */
    Result<JSONObject> verifyOrder(OrderCreateDTO dto);

    /**
     * 创建订单
     * 
     * @param userId 用户ID
     * @param dto 订单创建DTO
     * @return 订单创建响应
     */
    OrderCreateResponseDTO createOrder(Long userId, OrderCreateDTO dto);

    /**
     * 根据订单号查询订单详情
     * 
     * @param userId 用户ID
     * @param orderNo 订单号
     * @return 订单详情
     */
    OrderDetailDTO getOrderByNo(Long userId, String orderNo);

    /**
     * 根据订单号查询订单完整信息
     *
     * @param userId 用户ID
     * @param orderNo 订单号
     * @return 订单信息
     */
    OrderInfo getOrderByNoAndUserId(Long userId, String orderNo);

    /**
     * 分页查询订单列表
     * 
     * @param userId 用户ID
     * @param queryDTO 查询条件
     * @return 订单列表
     */
    PageResult<OrderDetailDTO> getOrderList(Long userId, OrderListQueryDTO queryDTO);

    /**
     * 取消订单
     * 
     * @param userId 用户ID
     * @param orderNo 订单号
     * @param reason 取消原因
     * @return 是否成功
     */
    boolean cancelOrder(Long userId, String orderNo, String reason);

    /**
     * 确认收货
     * 
     * @param userId 用户ID
     * @param orderNo 订单号
     * @return 是否成功
     */
    boolean confirmReceive(Long userId, String orderNo);

    /**
     * 卖家核销自提订单
     *
     * @param sellerId 卖家用户ID
     * @param orderNo 订单号
     * @param verifyCode 核销码
     * @return 是否成功
     */
    boolean verifyPickup(Long sellerId, String orderNo, String verifyCode);

    /**
     * 撤销退款
     * 
     * @param userId 用户ID
     * @param orderNo 订单号
     * @return 是否成功
     */
    boolean cancelRefund(Long userId, String orderNo);

    /**
     * 删除订单（买家）
     * 
     * @param userId 用户ID
     * @param orderNo 订单号
     * @return 是否成功
     */
    boolean deleteOrder(Long userId, String orderNo);

    /**
     * 统计用户订单数量
     * 
     * @param userId 用户ID
     * @param orderStatus 订单状态（可选）
     * @return 订单数量
     */
    Long countUserOrders(Long userId, Integer orderStatus);

    /**
     * 申请退款
     * 
     * @param userId 用户ID
     * @param body 退款信息DTO
     * @return 是否成功
     */
    boolean refundOrder(Long userId, OrderRefundDTO body);

    /**
     * 买家填写退货物流信息
     * 
     * @param userId 用户ID
     * @param orderNo 订单号
     * @param logisticsCompany 物流公司
     * @param trackingNo 物流单号
     * @param returnAddress 退货地址
     * @return 是否成功
     */
    boolean buyerShipReturn(Long userId, String orderNo, String logisticsCompany, String trackingNo, String returnAddress);
}
