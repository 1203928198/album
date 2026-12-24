package com.example.ht.payment.service;

import com.example.ht.payment.dto.PaymentPrepareRequestDTO;
import com.example.ht.payment.dto.PaymentPrepareResponseDTO;

/**
 * 支付准备服务接口
 * 专用于购物车结算场景，整合订单创建和支付准备
 *
 * @author ysg - 资深架构师
 * @since 2025-11-27
 */
public interface PaymentPrepareService {

    /**
     * 支付准备（购物车结算专用）
     *
     * 完整流程：
     * 1. 验证用户权限（购物车项是否属于当前用户）
     * 2. 验证商品库存和价格
     * 3. 重新计算订单金额（防止前端篡改）- 安全关键
     * 4. 验证收货地址
     * 5. 创建订单和订单项
     * 6. 扣减库存（原子操作）
     * 7. 创建支付订单
     * 8. 生成支付签名（在后端完成）- 安全关键
     * 9. 清空已购买的购物车项
     * 10. 返回订单信息和已签名的支付参数
     *
     * 安全要点：
     * - 前端传入的金额仅供参考，后端会根据数据库价格重新计算
     * - 所有支付密钥由后端保管，签名在后端生成
     * - 库存扣减使用原子操作，防止超卖
     * - 事务保证数据一致性
     *
     * @param userId 用户ID
     * @param request 支付准备请求
     * @param clientIp 客户端IP地址
     * @return 支付准备响应（包含订单信息和已签名的支付参数）
     * @throws IllegalArgumentException 参数错误（商品不存在、已下架等）
     * @throws IllegalStateException 状态错误（库存不足、地址无效、价格变更等）
     * @throws SecurityException 权限错误（购物车项不属于当前用户）
     */
    PaymentPrepareResponseDTO preparePayment(Long userId, PaymentPrepareRequestDTO request, String clientIp);
}
