package com.example.ht.storage.service.impl;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.ht.common.ErrorCode;
import com.example.ht.common.MpProductIdSupport;
import com.example.ht.entity.OrderInfo;
import com.example.ht.enums.OrderType;
import com.example.ht.exception.BusinessException;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.payment.dto.PaymentResponseDTO;
import com.example.ht.payment.dto.PlatformPaymentRequest;
import com.example.ht.payment.dto.VirtualPayResponseDto;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.enums.PaymentStatus;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.example.ht.payment.service.PlatformPaymentService;
import com.example.ht.payment.service.VirtualPaymentService;
import com.example.ht.storage.dto.StoragePackageCreateDTO;
import com.example.ht.storage.dto.StoragePackageDTO;
import com.example.ht.storage.dto.UserStoragePurchaseDTO;
import com.example.ht.storage.entity.StoragePackage;
import com.example.ht.storage.entity.UserStoragePurchase;
import com.example.ht.storage.mapper.StoragePackageMapper;
import com.example.ht.storage.mapper.UserStoragePurchaseMapper;
import com.example.ht.storage.service.StoragePackageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class StoragePackageServiceImpl implements StoragePackageService {

    private final StoragePackageMapper storagePackageMapper;
    private final OrderInfoMapper orderInfoMapper;
    private final PlatformPaymentService platformPaymentService;
    private final UserStoragePurchaseMapper userStoragePurchaseMapper;
    private final PaymentOrderMapper paymentOrderMapper;
    private final VirtualPaymentService virtualPaymentService;

    /** 时长类型 -> 天数 映射 */
    private static final Map<Integer, Integer> DURATION_TYPE_DAYS_MAP = new HashMap<>();
    /** 时长类型 -> 显示文本 映射 */
    private static final Map<Integer, String> DURATION_TYPE_TEXT_MAP = new HashMap<>();

    static {
        DURATION_TYPE_DAYS_MAP.put(1, 7);     // 周
        DURATION_TYPE_DAYS_MAP.put(2, 30);    // 月
        DURATION_TYPE_DAYS_MAP.put(3, 90);    // 季
        DURATION_TYPE_DAYS_MAP.put(4, 180);   // 半年
        DURATION_TYPE_DAYS_MAP.put(5, 365);   // 年
        DURATION_TYPE_DAYS_MAP.put(6, 730);   // 2年
        DURATION_TYPE_DAYS_MAP.put(7, 1095);  // 3年

        DURATION_TYPE_TEXT_MAP.put(1, "周");
        DURATION_TYPE_TEXT_MAP.put(2, "月");
        DURATION_TYPE_TEXT_MAP.put(3, "季");
        DURATION_TYPE_TEXT_MAP.put(4, "半年");
        DURATION_TYPE_TEXT_MAP.put(5, "年");
        DURATION_TYPE_TEXT_MAP.put(6, "2年");
        DURATION_TYPE_TEXT_MAP.put(7, "3年");
    }

    /**
     * 根据时长类型获取天数
     */
    public static Integer getDurationDays(Integer durationType) {
        return durationType != null ? DURATION_TYPE_DAYS_MAP.get(durationType) : null;
    }

    /**
     * 根据时长类型获取显示文本
     */
    public static String getDurationText(Integer durationType) {
        return durationType != null ? DURATION_TYPE_TEXT_MAP.get(durationType) : null;
    }

    @Override
    public List<StoragePackageDTO> getAvailablePackages() {
        LambdaQueryWrapper<StoragePackage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StoragePackage::getStatus, 1)
                // 会员/云空间有效期上限 2 年，不再在售「2年(6)/3年(7)」现购套餐
                .and(w -> w.isNull(StoragePackage::getDurationType)
                           .or()
                           .le(StoragePackage::getDurationType, 5))
                .orderByAsc(StoragePackage::getSortOrder)
                .orderByAsc(StoragePackage::getPrice);
        List<StoragePackage> list = storagePackageMapper.selectList(wrapper);
        return list.stream().map(this::toDTO).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentResponseDTO purchasePackage(Long userId, Long packageId, String wxCode, HttpServletRequest request) {
        // 1. 查询套餐并校验
        StoragePackage pkg = storagePackageMapper.selectById(packageId);
        checkBuyEnable(pkg, userId);

       /* // 2. 生成订单号
        String orderNo = "STORAGE_" + System.currentTimeMillis() + "_" + userId;

        // 3. 创建业务订单 (order_info)
        OrderInfo orderInfo = new OrderInfo();
        orderInfo.setOrderNo(orderNo);
        orderInfo.setOrderType(OrderType.STORAGE_PACKAGE.getCode());
        orderInfo.setUserId(userId);
        orderInfo.setSellerId(0L);
        orderInfo.setProductId(packageId);
        orderInfo.setProductName(pkg.getName());
        orderInfo.setQuantity(1);
        orderInfo.setUnitPrice(pkg.getPrice());
        orderInfo.setTotalAmount(pkg.getPrice());
        orderInfo.setOrderStatus(0);
        orderInfo.setPayStatus(0);
        orderInfo.setCreateTime(LocalDateTime.now());
        orderInfoMapper.insert(orderInfo);

        log.info("存储套餐订单已创建: orderNo={}, userId={}, packageId={}, amount={}",
                orderNo, userId, packageId, pkg.getPrice());*/
        OrderInfo orderInfo = createOrder(pkg, userId);

        // 4. 获取客户端IP
        String clientIp = getClientIp(request);

        // 5. 调用平台支付服务
        PlatformPaymentRequest payRequest = PlatformPaymentRequest.builder()
                .userId(userId)
                .bizOrderNo(orderInfo.getOrderNo())
                .amount(pkg.getPrice())
                .orderType(OrderType.STORAGE_PACKAGE.name())
                .subject("存储扩容-" + pkg.getName())
                .clientIp(clientIp)
                .payerWxCode(wxCode)
                .build();

        return platformPaymentService.createPlatformPayment(payRequest);
    }

    @Override
    public List<StoragePackageDTO> getAllPackages() {
        LambdaQueryWrapper<StoragePackage> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(StoragePackage::getSortOrder)
                .orderByAsc(StoragePackage::getId);
        List<StoragePackage> list = storagePackageMapper.selectList(wrapper);
        return list.stream().map(entity -> {
            StoragePackageDTO dto = toDTO(entity);
            // 道具ID 只在管理端返回：用户端 /storage/packages 不暴露微信道具ID
            // （小程序下单时服务端按套餐ID 自己取，客户端不需要该值）
            dto.setMpProductId(entity.getMpProductId());
            return dto;
        }).collect(Collectors.toList());
    }

    @Override
    public void createPackage(StoragePackageCreateDTO dto) {
        StoragePackage entity = new StoragePackage();
        entity.setName(dto.getName());
        entity.setStorageGb(dto.getStorageGb());
        entity.setPrice(dto.getPrice());
        entity.setOriginalPrice(dto.getOriginalPrice());
        entity.setDescription(dto.getDescription());
        entity.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
        entity.setStatus(dto.getStatus() != null ? dto.getStatus() : 1);
        entity.setDurationType(dto.getDurationType());
        entity.setDurationValue(getDurationDays(dto.getDurationType()));
        // 道具ID：归一化后写入，留空 = NULL（不预设、不自动生成）
        entity.setMpProductId(MpProductIdSupport.trimToNull(dto.getMpProductId()));
        storagePackageMapper.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updatePackage(StoragePackageCreateDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "套餐ID不能为空");
        }
        StoragePackage entity = storagePackageMapper.selectById(dto.getId());
        if (entity == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "套餐不存在");
        }
        if (dto.getName() != null) entity.setName(dto.getName());
        if (dto.getStorageGb() != null) entity.setStorageGb(dto.getStorageGb());
        if (dto.getPrice() != null) entity.setPrice(dto.getPrice());
        if (dto.getOriginalPrice() != null) entity.setOriginalPrice(dto.getOriginalPrice());
        if (dto.getDescription() != null) entity.setDescription(dto.getDescription());
        if (dto.getSortOrder() != null) entity.setSortOrder(dto.getSortOrder());
        if (dto.getStatus() != null) entity.setStatus(dto.getStatus());
        if (dto.getDurationType() != null) {
            entity.setDurationType(dto.getDurationType());
            entity.setDurationValue(getDurationDays(dto.getDurationType()));
        }
        storagePackageMapper.updateById(entity);

        // 道具ID 单独处理（和其它字段分开，因为要支持"清空"）：
        //   · 字段缺省（JSON 里没传，例如首页只改状态）→ 不动它；
        //   · 传了值 → 写入 trim 后的值；
        //   · 传了空串/空白 → 清空。
        // 清空必须显式写 SQL：updateById 会忽略 null，而且空串会在唯一索引上互相冲突 → 统一置 NULL。
        if (dto.getMpProductId() != null) {
            String mpProductId = MpProductIdSupport.trimToNull(dto.getMpProductId());
            LambdaUpdateWrapper<StoragePackage> mpWrapper = new LambdaUpdateWrapper<>();
            mpWrapper.eq(StoragePackage::getId, dto.getId());
            if (mpProductId != null) {
                mpWrapper.set(StoragePackage::getMpProductId, mpProductId);
            } else {
                mpWrapper.setSql("mp_product_id = NULL");
            }
            storagePackageMapper.update(null, mpWrapper);
            log.info("更新存储套餐道具ID，套餐ID：{}，道具ID：{}", dto.getId(), mpProductId);
        }
    }

    @Override
    public void deletePackage(Long id) {
        storagePackageMapper.deleteById(id);
    }

    @Override
    public List<UserStoragePurchaseDTO> getUserPurchaseList(Long userId) {
        // 1. 查询用户所有购买记录，按购买时间倒序
        LambdaQueryWrapper<UserStoragePurchase> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UserStoragePurchase::getUserId, userId)
               .orderByDesc(UserStoragePurchase::getPurchaseTime);
        List<UserStoragePurchase> purchases = userStoragePurchaseMapper.selectList(wrapper);

        if (purchases.isEmpty()) {
            return new ArrayList<>();
        }

        // 2. 批量查询关联的订单价格
        List<String> orderNos = purchases.stream()
                .map(UserStoragePurchase::getOrderNo)
                .collect(Collectors.toList());

        Map<String, BigDecimal> orderPriceMap = new HashMap<>();
        if (!orderNos.isEmpty()) {
            LambdaQueryWrapper<OrderInfo> orderWrapper = new LambdaQueryWrapper<>();
            orderWrapper.in(OrderInfo::getOrderNo, orderNos)
                        .select(OrderInfo::getOrderNo, OrderInfo::getTotalAmount);
            List<OrderInfo> orders = orderInfoMapper.selectList(orderWrapper);
            for (OrderInfo order : orders) {
                orderPriceMap.put(order.getOrderNo(), order.getTotalAmount());
            }
        }

        // 3. 批量查询关联的套餐信息（获取durationType）
        Set<Long> packageIds = purchases.stream()
                .map(UserStoragePurchase::getPackageId)
                .collect(Collectors.toSet());

        Map<Long, StoragePackage> packageMap = new HashMap<>();
        if (!packageIds.isEmpty()) {
            List<StoragePackage> packages = storagePackageMapper.selectBatchIds(packageIds);
            for (StoragePackage pkg : packages) {
                packageMap.put(pkg.getId(), pkg);
            }
        }

        // 4. 转换为 DTO
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        LocalDateTime now = LocalDateTime.now();

        return purchases.stream().map(purchase -> {
            // 容量显示（续费记录storage_bytes=0，从套餐信息取）
            StoragePackage pkg = packageMap.get(purchase.getPackageId());
            String storageDisplay;
            if (purchase.getStorageBytes() != null && purchase.getStorageBytes() > 0) {
                long gb = purchase.getStorageBytes() / (1024L * 1024L * 1024L);
                storageDisplay = gb + "GB";
            } else if (pkg != null && pkg.getStorageGb() != null) {
                storageDisplay = pkg.getStorageGb() + "GB";
            } else {
                storageDisplay = "";
            }

            // 剩余天数
            int remainingDays = 0;
            if (purchase.getExpireTime() != null && purchase.getExpireTime().isAfter(now)) {
                remainingDays = (int) ChronoUnit.DAYS.between(now.toLocalDate(),
                        purchase.getExpireTime().toLocalDate());
            }

            // 时长文本
            String durationText = "";
            if (pkg != null && pkg.getDurationType() != null) {
                durationText = getDurationText(pkg.getDurationType());
            }

            // 状态：即使 status=1 但已过期也显示"已过期"
            boolean isActive = purchase.getStatus() == 1
                    && purchase.getExpireTime() != null
                    && purchase.getExpireTime().isAfter(now);

            return UserStoragePurchaseDTO.builder()
                    .id(purchase.getId())
                    .packageId(purchase.getPackageId())
                    .packageName(purchase.getPackageName())
                    .storageDisplay(storageDisplay)
                    .storageBytes(purchase.getStorageBytes())
                    .price(orderPriceMap.getOrDefault(purchase.getOrderNo(), BigDecimal.ZERO))
                    .orderNo(purchase.getOrderNo())
                    .purchaseTime(purchase.getPurchaseTime() != null
                            ? purchase.getPurchaseTime().format(formatter) : "")
                    .expireTime(purchase.getExpireTime() != null
                            ? purchase.getExpireTime().format(formatter) : "")
                    .status(isActive ? 1 : 0)
                    .statusText(isActive ? "生效中" : "已过期")
                    .remainingDays(remainingDays)
                    .durationText(durationText != null ? durationText : "")
                    .build();
        }).collect(Collectors.toList());
    }

    private StoragePackageDTO toDTO(StoragePackage entity) {
        return StoragePackageDTO.builder()
                .id(entity.getId())
                .name(entity.getName())
                .storageGb(entity.getStorageGb())
                .price(entity.getPrice())
                .originalPrice(entity.getOriginalPrice())
                .description(entity.getDescription())
                .sortOrder(entity.getSortOrder())
                .status(entity.getStatus())
                .durationType(entity.getDurationType())
                .durationValue(entity.getDurationValue())
                .durationText(getDurationText(entity.getDurationType()))
                .build();
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }

    private void checkBuyEnable(StoragePackage pkg, Long userId) throws BusinessException {
        if (pkg == null || pkg.getStatus() != 1) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "套餐不存在或已下架");
        }

    }

    /**
     * 创建业务订单,写入数据库
     * @return
     */
    private OrderInfo createOrder(StoragePackage pkg, Long userId) {
        String orderNo = "STORAGE_" + System.currentTimeMillis() + "_" + userId;

        OrderInfo orderInfo = new OrderInfo();
        orderInfo.setOrderNo(orderNo);
        orderInfo.setOrderType(OrderType.STORAGE_PACKAGE.getCode());
        orderInfo.setUserId(userId);
        orderInfo.setSellerId(0L);
        orderInfo.setProductId(pkg.getId());
        orderInfo.setProductName(pkg.getName());
        orderInfo.setQuantity(1);
        orderInfo.setUnitPrice(pkg.getPrice());
        orderInfo.setTotalAmount(pkg.getPrice());
        orderInfo.setOrderStatus(0);
        orderInfo.setPayStatus(0);
        orderInfo.setCreateTime(LocalDateTime.now());
        orderInfoMapper.insert(orderInfo);

        log.info("存储套餐订单已创建: orderNo={}, userId={}, packageId={}, amount={}",
                orderNo, userId, pkg.getId(), pkg.getPrice());
        return orderInfo;
    }

    /**
     * 微信虚拟支付购买存储套餐（小程序端）
     * 创建支付订单，支付成功后自动开通存储套餐
     *
     * @param userId 用户ID
     * @param packageId 套餐ID
     * @param code 微信登录凭证（code）
     * @param userIp 用户IP地址
     * @return 支付响应（包含调起微信支付所需参数）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public VirtualPayResponseDto purchaseByWechatVirtualPay(Long userId, Long packageId,
                                                            String code, String userIp) throws Exception {
        StoragePackage pkg = storagePackageMapper.selectById(packageId);
        checkBuyEnable(pkg, userId);
        OrderInfo orderInfo = createOrder(pkg, userId);
        // 同步创建支付订单
        PaymentOrder paymentOrder = new PaymentOrder();
        paymentOrder.setBizOrderNo(orderInfo.getOrderNo());
        paymentOrder.setUserId(userId);
        paymentOrder.setPayMethod("WECHAT_VIRTUAL_PAY");
        paymentOrder.setPayType("WECHAT");
        paymentOrder.setPayScene("MINI_PROGRAM");
        // 格式化时间戳为LocalDateTime
        paymentOrder.setCreateTime(LocalDateTime.now());
        paymentOrder.setPayStatus(PaymentStatus.PENDING.getCode());
        paymentOrder.setPaymentAmount(orderInfo.getTotalAmount());
        paymentOrder.setCurrency("CNY");
        paymentOrder.setClientIp(userIp);
        String payOrderNo = "PAY" + System.currentTimeMillis() + IdUtil.randomUUID().substring(0, 8);
        paymentOrder.setPayOrderNo(payOrderNo);
        paymentOrderMapper.insert(paymentOrder);

        // 调用虚拟支付服务创建支付响应
        VirtualPayResponseDto payResponse = virtualPaymentService.createPayResponse(orderInfo.getOrderNo(),
                orderInfo.getUnitPrice(),
                orderInfo.getUnitPrice(),
                1,
                pkg.getMpProductId(), code, OrderType.STORAGE_PACKAGE.getName());
        return payResponse;
    }


}
