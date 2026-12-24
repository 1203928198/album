package com.example.ht.service;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.dto.OrderCreateDTO;
import com.example.ht.dto.OrderCreateResponseDTO;
import com.example.ht.dto.OrderDetailDTO;
import com.example.ht.dto.OrderListQueryDTO;
import com.example.ht.dto.OrderRefundDTO;
import com.example.ht.dto.SaveShipInfoDTO;
import com.example.ht.dto.ShipPackagesDTO;
import com.example.ht.dto.UpdateLogisticsDTO;
import com.example.ht.entity.OrderInfo;

import cn.hutool.json.JSONObject;

/**
 * 订单Service接口（管理端）
 *
 * @author ht
 * @since 2024-01-01
 */
public interface OrderService {

    /**
     * 根据订单号查询订单完整信息
     *
     * @param userId 用户ID
     * @param orderNo 订单号
     * @return 订单信息
     */
    OrderInfo getOrderByNoAndUserId(Long userId, String orderNo);

    /**
     * 发货（卖家操作）
     *
     * @param sellerId 卖家ID
     * @param dto 发货信息（包含orderNo, logisticsCompany, trackingNo）
     * @return 是否成功
     */
    boolean shipOrder(Long sellerId, UpdateLogisticsDTO dto);

    /** 发货（多包裹首发） */
    boolean shipOrderWithPackages(Long sellerId, ShipPackagesDTO dto);

    /** 新增包裹 */
    boolean addPackage(Long sellerId, String orderNo, ShipPackagesDTO.PackageDTO pkg);

    /** 修改包裹公司/单号 */
    boolean updatePackage(Long sellerId, Long packageId, String logisticsCompany, String trackingNo);

    /** 删除包裹 */
    boolean deletePackage(Long sellerId, Long packageId);

    /** 重设包裹关联的订单项 */
    boolean setPackageItems(Long sellerId, Long packageId, java.util.List<Long> itemIds);

    /**
     * 卖家同意退款
     *
     * @param sellerId 卖家ID
     * @param orderNo 订单号
     * @return 是否成功
     */
    boolean approveRefund(Long sellerId, String orderNo);

    /**
     * 卖家拒绝退款
     *
     * @param sellerId 卖家ID
     * @param orderNo 订单号
     * @param reason 拒绝原因
     * @return 是否成功
     */
    boolean rejectRefund(Long sellerId, String orderNo, String reason);

    /**
     * 更新物流信息
     *
     * @param sellerId 卖家ID
     * @param dto 更新物流信息DTO
     * @return 是否成功
     */
    boolean updateLogistics(Long sellerId, UpdateLogisticsDTO dto);

    /**
     * 保存发货信息（不立即发货）
     *
     * @param sellerId 卖家ID
     * @param dto 发货信息DTO
     * @return 是否成功
     */
    boolean saveShipInfo(Long sellerId, SaveShipInfoDTO dto);

    /**
     * 卖家确认收到退货并完成退款
     *
     * @param sellerId 卖家ID
     * @param orderNo 订单号
     * @return 是否成功
     */
    boolean sellerConfirmReturn(Long sellerId, String orderNo);


    PageResult<OrderDetailDTO> getOrderList(Long userId, OrderListQueryDTO queryDTO);


    boolean confirmReceive(Long userId, String orderNo);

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
     * @return 订单详情DTO
     */
    OrderDetailDTO getOrderByNo(Long userId, String orderNo);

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
     * 申请退款
     *
     * @param userId 用户ID
     * @param dto 退款请求DTO
     * @return 是否成功
     */
    boolean refundOrder(Long userId, OrderRefundDTO dto);

    /**
     * 取消退款
     *
     * @param userId 用户ID
     * @param orderNo 订单号
     * @return 是否成功
     */
    boolean cancelRefund(Long userId, String orderNo);

    /**
     * 买家退货发货
     *
     * @param userId 用户ID
     * @param orderNo 订单号
     * @param logisticsCompany 物流公司
     * @param trackingNo 物流单号
     * @param returnAddress 退货地址
     * @return 是否成功
     */
    boolean buyerShipReturn(Long userId, String orderNo, String logisticsCompany, String trackingNo, String returnAddress);

    /**
     * 删除订单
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
     * @param orderStatus 订单状态
     * @return 订单数量
     */
    Long countUserOrders(Long userId, Integer orderStatus);

    /**
     * 验证订单
     *
     * @param dto 订单创建DTO
     * @return 验证结果
     */
    Result<JSONObject> verifyOrder(OrderCreateDTO dto);

}