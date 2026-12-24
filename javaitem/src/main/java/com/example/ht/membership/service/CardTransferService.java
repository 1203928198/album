package com.example.ht.membership.service;

import com.example.ht.common.PageResult;
import com.example.ht.entity.OrderInfo;
import com.example.ht.membership.dto.GiftPurchaseDTO;
import com.example.ht.membership.dto.SubordinateVO;
import com.example.ht.membership.dto.TransferCardDTO;
import com.example.ht.membership.dto.TransferResultVO;
import com.example.ht.payment.dto.VirtualPayCreateOrderDto;
import com.example.ht.payment.dto.VirtualPayResponseDto;

/**
 * 卡密赠送服务接口
 */
public interface CardTransferService {

    /**
     * 赠送卡密
     *
     * @param userId 代理商用户ID
     * @param dto    赠送请求
     * @return 赠送结果
     */
    TransferResultVO transferCards(Long userId, TransferCardDTO dto);

    /**
     * 赠送支付回调后完成赠送
     *
     * @param orderNo 赠送订单号
     */
    void completeTransferAfterPayment(String orderNo);

    /**
     * 取消超时赠送订单（定时任务调用）
     */
    void cancelExpiredTransfers();

    /**
     * 获取下级代理商列表（分页）
     *
     * @param userId 当前代理商用户ID
     * @param page 页码
     * @param pageSize 每页数量
     * @return 下级代理商分页结果
     */
    PageResult<SubordinateVO> getSubordinates(Long userId, Integer page, Integer pageSize);

    /**
     * 购买新卡密赠送给下级
     *
     * @param userId 代理商用户ID
     * @param dto 赠送购买请求
     * @param code 微信登录code（微信支付时需要）
     * @param httpRequest HTTP请求
     * @return 赠送结果
     */
    TransferResultVO giftPurchase(Long userId, GiftPurchaseDTO dto, String code,
                                   javax.servlet.http.HttpServletRequest httpRequest);

    /**
     * 微信虚拟支付购买卡密赠送订单
     * 不考虑佣金支付的情况，佣金支付走agent/gift-purchase接口
     * @param userId
     * @param dto
     * @param userIp
     * @return
     */
    VirtualPayResponseDto purchaseCardTransferByWechatVirtualPay(Long userId, VirtualPayCreateOrderDto dto, String userIp) throws Exception;

    /**
     * 赠送购买支付回调后生成卡密（微信支付路径）
     *
     * @param orderInfo 订单信息
     */
    void completeGiftPurchaseAfterPayment(OrderInfo orderInfo);
}
