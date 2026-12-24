package com.example.ht.imagesearch.service.impl;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.ErrorCode;
import com.example.ht.entity.OrderInfo;
import com.example.ht.enums.OrderType;
import com.example.ht.exception.BusinessException;
import com.example.ht.imagesearch.dto.SyncBoostGrantDTO;
import com.example.ht.imagesearch.dto.SyncBoostPackageDTO;
import com.example.ht.imagesearch.entity.SyncBoostGrant;
import com.example.ht.imagesearch.entity.SyncBoostPackage;
import com.example.ht.imagesearch.mapper.SyncBoostGrantMapper;
import com.example.ht.imagesearch.mapper.SyncBoostPackageMapper;
import com.example.ht.imagesearch.service.SyncBoostUserService;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.payment.dto.VirtualPayResponseDto;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.enums.PaymentStatus;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.example.ht.payment.service.VirtualPaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 同步加速套餐用户端购买服务实现（需求10.1 用户自助购买加速套餐）
 *
 * <p>购买下单/微信虚拟支付链路仿照 storage 模块
 * {@link com.example.ht.storage.service.impl.StoragePackageServiceImpl#purchaseByWechatVirtualPay}
 * （createOrder + PaymentOrder(PENDING) + virtualPaymentService.createPayResponse）。
 * 支付成功后的开通动作由 SyncBoostPaymentSuccessHandler 调用
 * {@link SyncBoostPackageService#grant} 完成（grant 内含 Python 优先队列同步）。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SyncBoostUserServiceImpl implements SyncBoostUserService {

    private final SyncBoostPackageMapper syncBoostPackageMapper;
    private final SyncBoostGrantMapper syncBoostGrantMapper;
    private final OrderInfoMapper orderInfoMapper;
    private final PaymentOrderMapper paymentOrderMapper;
    private final VirtualPaymentService virtualPaymentService;

    @Override
    public List<SyncBoostPackageDTO> listEnabledPackages() {
        LambdaQueryWrapper<SyncBoostPackage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SyncBoostPackage::getStatus, 1)
                .orderByAsc(SyncBoostPackage::getSortNo)
                .orderByAsc(SyncBoostPackage::getId);
        List<SyncBoostPackage> list = syncBoostPackageMapper.selectList(wrapper);
        return list.stream().map(this::toPackageDTO).collect(Collectors.toList());
    }

    @Override
    public SyncBoostGrantDTO getActiveGrant(Long userId) {
        if (userId == null || userId <= 0) {
            return null;
        }
        LocalDateTime now = LocalDateTime.now();
        SyncBoostGrant grant = syncBoostGrantMapper.selectOne(new LambdaQueryWrapper<SyncBoostGrant>()
                .eq(SyncBoostGrant::getUserId, userId)
                .gt(SyncBoostGrant::getExpireTime, now)
                .orderByDesc(SyncBoostGrant::getExpireTime)
                .last("LIMIT 1"));
        if (grant == null) {
            return null;
        }
        // 套餐名（套餐可能已删除/下架，做空安全处理）
        String packageName = null;
        if (grant.getPackageId() != null) {
            SyncBoostPackage pkg = syncBoostPackageMapper.selectById(grant.getPackageId());
            packageName = pkg == null ? null : pkg.getName();
        }
        long remainingDays = grant.getExpireTime() == null ? 0L
                : ChronoUnit.DAYS.between(now.toLocalDate(), grant.getExpireTime().toLocalDate());
        return SyncBoostGrantDTO.builder()
                .id(grant.getId())
                .userId(grant.getUserId())
                .packageId(grant.getPackageId())
                .packageName(packageName)
                .level(grant.getLevel())
                .levelText(levelText(grant.getLevel()))
                .expireTime(grant.getExpireTime())
                .remainingDays(Math.max(0L, remainingDays))
                .source(grant.getSource())
                .build();
    }

    /**
     * 用户端：微信虚拟支付购买同步加速套餐（小程序端）
     * 创建业务订单（OrderType.SYNC_BOOST）+ 支付订单（PENDING），返回调起微信虚拟支付参数。
     * 支付成功后由 SyncBoostPaymentSuccessHandler 复用 syncBoostPackageService.grant 开通/续期。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public VirtualPayResponseDto purchaseByWechatVirtualPay(Long userId, Long packageId, String wxCode,
                                                            String userIp) throws Exception {
        // 1. 查询套餐并校验（仅允许购买启用中的套餐）
        SyncBoostPackage pkg = syncBoostPackageMapper.selectById(packageId);
        checkBuyEnable(pkg, userId);

        // 2. 创建业务订单（order_info）
        OrderInfo orderInfo = createOrder(pkg, userId);

        // 3. 同步创建支付订单（payment_order，待支付）
        PaymentOrder paymentOrder = new PaymentOrder();
        paymentOrder.setBizOrderNo(orderInfo.getOrderNo());
        paymentOrder.setUserId(userId);
        paymentOrder.setPayMethod("WECHAT_VIRTUAL_PAY");
        paymentOrder.setPayType("WECHAT");
        paymentOrder.setPayScene("MINI_PROGRAM");
        paymentOrder.setCreateTime(LocalDateTime.now());
        paymentOrder.setPayStatus(PaymentStatus.PENDING.getCode());
        paymentOrder.setPaymentAmount(orderInfo.getTotalAmount());
        paymentOrder.setCurrency("CNY");
        paymentOrder.setClientIp(userIp);
        String payOrderNo = "PAY" + System.currentTimeMillis() + IdUtil.randomUUID().substring(0, 8);
        paymentOrder.setPayOrderNo(payOrderNo);
        paymentOrderMapper.insert(paymentOrder);

        // 4. 调用虚拟支付服务创建支付响应
        // 微信虚拟支付需要道具商品ID（mp_product_id）：管理端在微信后台配置虚拟道具后，
        // 把商品ID填到套餐（mp_product_id）再开放购买；为空时下单仍成功，但小程序端
        // 调起 requestVirtualPayment 会因 productId 缺失失败，需在配置后重试。
        VirtualPayResponseDto payResponse = virtualPaymentService.createPayResponse(
                orderInfo.getOrderNo(),
                orderInfo.getUnitPrice(),
                orderInfo.getUnitPrice(),
                1,
                pkg.getMpProductId(),
                wxCode,
                OrderType.SYNC_BOOST.getName());
        log.info("同步加速套餐微信虚拟支付订单已创建: orderNo={}, userId={}, packageId={}, amount={}",
                orderInfo.getOrderNo(), userId, pkg.getId(), orderInfo.getTotalAmount());
        return payResponse;
    }

    // ------------------------------------------------------------------
    // 私有辅助方法
    // ------------------------------------------------------------------

    /**
     * 创建同步加速业务订单并落库
     */
    private OrderInfo createOrder(SyncBoostPackage pkg, Long userId) {
        String orderNo = "SYNCBOOST_" + System.currentTimeMillis() + "_" + userId;

        BigDecimal price = yuanPrice(pkg.getPriceCent());
        OrderInfo orderInfo = new OrderInfo();
        orderInfo.setOrderNo(orderNo);
        orderInfo.setOrderType(OrderType.SYNC_BOOST.getCode());
        orderInfo.setUserId(userId);
        orderInfo.setSellerId(0L);
        orderInfo.setProductId(pkg.getId());
        orderInfo.setProductName(pkg.getName());
        orderInfo.setQuantity(1);
        orderInfo.setUnitPrice(price);
        orderInfo.setTotalAmount(price);
        orderInfo.setOrderStatus(0);
        orderInfo.setPayStatus(0);
        orderInfo.setCreateTime(LocalDateTime.now());
        orderInfoMapper.insert(orderInfo);

        log.info("同步加速套餐订单已创建: orderNo={}, userId={}, packageId={}, amount={}",
                orderNo, userId, pkg.getId(), price);
        return orderInfo;
    }

    /**
     * 分转元（保留两位小数）：1990分 -> 19.90元
     */
    private BigDecimal yuanPrice(Long priceCent) {
        if (priceCent == null) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(priceCent).movePointLeft(2);
    }

    /**
     * 校验套餐是否存在且处于启用状态
     */
    private void checkBuyEnable(SyncBoostPackage pkg, Long userId) throws BusinessException {
        if (pkg == null || pkg.getStatus() == null || pkg.getStatus() != 1) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "套餐不存在或已下架");
        }
    }

    /**
     * 套餐实体 -> 用户端展示 DTO（价格由分转元）
     */
    private SyncBoostPackageDTO toPackageDTO(SyncBoostPackage entity) {
        return SyncBoostPackageDTO.builder()
                .id(entity.getId())
                .name(entity.getName())
                .price(yuanPrice(entity.getPriceCent()))
                .priceCent(entity.getPriceCent())
                .days(entity.getDays())
                .level(entity.getLevel())
                .levelText(levelText(entity.getLevel()))
                .remark(entity.getRemark())
                .build();
    }

    /**
     * 加速级别 -> 展示文本（1普通 2优先 3极速）
     */
    private String levelText(Integer level) {
        if (level == null) {
            return "";
        }
        switch (level) {
            case 1:
                return "普通";
            case 2:
                return "优先";
            case 3:
                return "极速";
            default:
                return "未知";
        }
    }
}
