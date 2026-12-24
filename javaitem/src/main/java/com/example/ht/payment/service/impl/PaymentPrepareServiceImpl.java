package com.example.ht.payment.service.impl;

import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import com.example.ht.entity.OrderInfo;
import com.example.ht.entity.OrderItem;
import com.example.ht.entity.UserAddress;
import com.example.ht.exception.BusinessException;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.mapper.OrderItemMapper;
import com.example.ht.mapper.UserAddressMapper;
import com.example.ht.payment.dto.PaymentPrepareRequestDTO;
import com.example.ht.payment.dto.PaymentPrepareResponseDTO;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.example.ht.payment.service.PaymentPrepareService;
import com.example.ht.payment.service.PaymentSignatureService;
import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ProductSpec;
import com.example.ht.product.entity.ShoppingCart;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.mapper.ProductSpecMapper;
import com.example.ht.product.mapper.ShoppingCartMapper;
import com.example.ht.product.service.ProductPriceService;
import com.example.ht.product.util.CartPriceUtils;
import com.example.ht.shopstat.event.ShopStatProductChangedEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 支付准备服务实现类
 * 专用于购物车结算场景，整合订单创建和支付准备
 *
 * @author ysg - 资深架构师
 * @since 2025-11-27
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentPrepareServiceImpl implements PaymentPrepareService {

    private final ShoppingCartMapper shoppingCartMapper;
    private final ProductMapper productMapper;
    private final ProductSpecMapper productSpecMapper;
    private final UserAddressMapper userAddressMapper;
    private final OrderInfoMapper orderInfoMapper;
    private final OrderItemMapper orderItemMapper;
    private final PaymentOrderMapper paymentOrderMapper;
    private final PaymentSignatureService paymentSignatureService;
    private final ObjectMapper objectMapper;
    private final ProductPriceService productPriceService;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 支付准备（购物车结算专用）
     * 完整流程：订单创建 + 库存扣减 + 支付订单创建 + 签名生成 + 购物车清理
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentPrepareResponseDTO preparePayment(Long userId, PaymentPrepareRequestDTO request, String clientIp) {
        try {
            log.info("[支付准备] 开始处理，用户ID：{}，购物车项数：{}，前端金额：{}",
                    userId, request.getCartItemIds().size(), request.getClientTotalAmount());

            // ========== 第1步：验证购物车项权限 ==========
            List<ShoppingCart> cartItems = validateCartItemOwnership(userId, request.getCartItemIds());
            log.info("[支付准备] 购物车项权限验证通过，项数：{}", cartItems.size());

            // ========== 第2步：验证商品并获取详情 ==========
            Map<String, ProductSpec> specMap = new HashMap<>();

            List<Long> productIds = request.getItems().stream()
                    .map(PaymentPrepareRequestDTO.CartItemInfo::getProductId)
                    .filter(Objects::nonNull)
                    .distinct()
                    .collect(Collectors.toList());

            List<Product> products = productMapper.selectBatchIds(productIds);
            productPriceService.calculateDisplayPrices(products, userId);
            Map<Long, Product> productMap = products.stream()
                    .collect(Collectors.toMap(Product::getId, p -> p));

            for (PaymentPrepareRequestDTO.CartItemInfo item : request.getItems()) {
                Product product = productMap.get(item.getProductId());
                if (product == null) {
                    throw new IllegalArgumentException("商品不存在：ID=" + item.getProductId());
                }
                if (product.getStatus() != 1) {
                    throw new IllegalArgumentException("商品已下架：" + product.getName());
                }
            }

            Map<Long, List<ProductSpec>> specsByProductId = productSpecMapper.selectByProductIds(productIds).stream()
                    .collect(Collectors.groupingBy(ProductSpec::getProductId));

            for (PaymentPrepareRequestDTO.CartItemInfo item : request.getItems()) {
                ShoppingCart cart = cartItems.stream()
                        .filter(c -> c.getId().equals(item.getCartItemId()))
                        .findFirst()
                        .orElse(null);
                if (cart == null || StrUtil.isBlank(cart.getProductSpec())) {
                    continue;
                }
                List<ProductSpec> productSpecs = specsByProductId.getOrDefault(item.getProductId(), Collections.emptyList());
                ProductSpec spec = CartPriceUtils.matchCartSpec(productSpecs, cart.getProductSpec());
                if (spec != null) {
                    specMap.put(cart.getId() + "_" + item.getProductId(), spec);
                }
            }
            log.info("[支付准备] 商品验证通过，商品数：{}", productMap.size());

            // ========== 第3步：重新计算订单金额（安全关键！）==========
            BigDecimal serverTotalAmount = BigDecimal.ZERO;
            List<OrderItemData> orderItemDataList = new ArrayList<>();
            Long sellerId = null;

            for (PaymentPrepareRequestDTO.CartItemInfo item : request.getItems()) {
                Product product = productMap.get(item.getProductId());

                // 从购物车项中找到对应项
                ShoppingCart cart = cartItems.stream()
                        .filter(c -> c.getId().equals(item.getCartItemId()))
                        .findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("购物车项不存在：ID=" + item.getCartItemId()));

                // 获取真实价格（优先使用规格价格，否则使用商品价格）
                BigDecimal realPrice;
                Integer realStock;
                String specKey = cart.getProductSpec();

                if (StrUtil.isNotBlank(specKey)) {
                    ProductSpec spec = specMap.get(cart.getId() + "_" + product.getId());
                    if (spec == null) {
                        throw new IllegalStateException("商品规格不存在：" + product.getName() + "，规格：" + specKey);
                    }
                    String priceKey = CartPriceUtils.getActivePriceKey(product.getDisplayPriceLabel());
                    realPrice = CartPriceUtils.resolveUnitPrice(product, spec, priceKey);
                    realStock = CartPriceUtils.resolveStock(product, spec, true);
                } else {
                    String priceKey = CartPriceUtils.getActivePriceKey(product.getDisplayPriceLabel());
                    realPrice = CartPriceUtils.resolveUnitPrice(product, null, priceKey);
                    realStock = CartPriceUtils.resolveStock(product, null, false);
                }

                // ✅ 验证库存
                if (realStock != null && realStock < item.getQuantity()) {
                    throw new IllegalStateException(String.format(
                            "商品[%s]库存不足，可用：%d，需要：%d",
                            product.getName(), realStock, item.getQuantity()));
                }

                // ✅ 验证价格是否变更（防止价格篡改）
                if (item.getPrice() != null && realPrice.compareTo(item.getPrice()) != 0) {
                    log.warn("[支付准备] 价格变更，商品：{}，前端价格：{}，后端价格：{}",
                            product.getName(), item.getPrice(), realPrice);
                    throw new IllegalStateException(String.format(
                            "商品[%s]价格已变更，请刷新后重试", product.getName()));
                }

                // ✅ 验证卖家一致性（同店铺下单）
                Long currentSellerId = product.getCreateUserId();
                if (sellerId == null) {
                    sellerId = currentSellerId;
                } else if (!sellerId.equals(currentSellerId)) {
                    throw new IllegalArgumentException("请分店铺分别下单");
                }

                // 计算小计
                BigDecimal subtotal = realPrice.multiply(new BigDecimal(item.getQuantity()));
                serverTotalAmount = serverTotalAmount.add(subtotal);

                // 保存订单项数据
                orderItemDataList.add(OrderItemData.builder()
                        .cartItemId(cart.getId())
                        .productId(product.getId())
                        .productName(product.getName())
                        .productImage(getProductImage(product, specMap.get(cart.getId() + "_" + product.getId())))
                        .productSpec(cart.getProductSpec())
                        .quantity(item.getQuantity())
                        .unitPrice(realPrice)
                        .totalAmount(subtotal)
                        .build());
            }

            // ✅ 验证金额是否与前端一致
            if (serverTotalAmount.compareTo(request.getClientTotalAmount()) != 0) {
                log.warn("[支付准备] 金额不一致，前端：{}，后端：{}",
                        request.getClientTotalAmount(), serverTotalAmount);
                throw new IllegalStateException(String.format(
                        "订单金额已变更（前端：%s，后端：%s），请刷新后重试",
                        request.getClientTotalAmount(), serverTotalAmount));
            }

            log.info("[支付准备] 金额计算完成，后端金额：{}，前端金额：{}",
                    serverTotalAmount, request.getClientTotalAmount());

            // ========== 第4步：验证收货地址 ==========
            UserAddress address = validateShippingAddress(userId, request.getShippingAddressId());
            log.info("[支付准备] 收货地址验证通过，收货人：{}", address.getName());

            // ========== 第5步：创建订单 ==========
            String orderNo = generateOrderNo();
            OrderInfo order = createOrder(userId, sellerId, orderNo, serverTotalAmount,
                    orderItemDataList.get(0), address, request.getRemark());
            log.info("[支付准备] 订单创建成功，订单号：{}", orderNo);

            // ========== 第6步：创建订单项并扣减库存 ==========
            createOrderItemsAndDeductInventory(orderNo, orderItemDataList, productMap, specMap);
            log.info("[支付准备] 订单项创建成功，库存扣减完成，项数：{}", orderItemDataList.size());

            // ========== 第7步：创建支付订单 ==========
            String payOrderNo = generatePayOrderNo();
            PaymentOrder paymentOrder = createPaymentOrder(
                    payOrderNo, orderNo, userId, sellerId, serverTotalAmount,
                    request.getPaymentMethod(), request.getPaymentChannel(), clientIp);
            log.info("[支付准备] 支付订单创建成功，支付订单号：{}", payOrderNo);

            // ========== 第8步：生成支付签名 ==========
            PaymentPrepareResponseDTO.PaymentParams paymentParams = generatePaymentSignature(
                    payOrderNo, serverTotalAmount, request.getPaymentChannel(),
                    orderItemDataList.get(0).getProductName());
            log.info("[支付准备] 支付签名生成成功");

            // ========== 第9步：清空已购买的购物车项 ==========
            clearCartItems(request.getCartItemIds());
            log.info("[支付准备] 购物车项清理完成，清理数：{}", request.getCartItemIds().size());

            // ========== 第10步：构建响应 ==========
            PaymentPrepareResponseDTO response = PaymentPrepareResponseDTO.builder()
                    .orderId(order.getId())
                    .orderNo(orderNo)
                    .totalAmount(serverTotalAmount)
                    .payOrderNo(payOrderNo)
                    .paymentParams(paymentParams)
                    .build();

            log.info("[支付准备] 处理完成，订单号：{}，支付订单号：{}，金额：{}",
                    orderNo, payOrderNo, serverTotalAmount);

            return response;

        } catch (IllegalArgumentException | IllegalStateException | SecurityException e) {
            // 业务异常，直接抛出
            log.warn("[支付准备] 业务异常：{}", e.getMessage());
            throw e;
        } catch (Exception e) {
            // 系统异常，包装后抛出
            log.error("[支付准备] 系统异常", e);
            throw new RuntimeException("支付准备失败：" + e.getMessage(), e);
        }
    }

    /**
     * 验证购物车项权限
     * 确保所有购物车项都属于当前用户
     */
    private List<ShoppingCart> validateCartItemOwnership(Long userId, List<Long> cartItemIds) {
        if (cartItemIds == null || cartItemIds.isEmpty()) {
            throw new IllegalArgumentException("购物车项ID列表不能为空");
        }

        List<ShoppingCart> cartItems = shoppingCartMapper.selectBatchIds(cartItemIds);

        if (cartItems.size() != cartItemIds.size()) {
            throw new IllegalArgumentException("部分购物车项不存在");
        }

        // 验证所有购物车项是否属于当前用户
        boolean allBelongToUser = cartItems.stream()
                .allMatch(cart -> cart.getUserId().equals(userId));

        if (!allBelongToUser) {
            log.warn("[支付准备] 权限验证失败，用户{}尝试访问其他用户的购物车项", userId);
            throw new SecurityException("无权访问该购物车项");
        }

        return cartItems;
    }

    /**
     * 验证收货地址
     */
    private UserAddress validateShippingAddress(Long userId, Long addressId) {
        UserAddress address = userAddressMapper.selectById(addressId);

        if (address == null) {
            throw new IllegalArgumentException("收货地址不存在");
        }

        if (!address.getUserId().equals(userId)) {
            log.warn("[支付准备] 地址权限验证失败，用户{}尝试使用其他用户的地址{}", userId, addressId);
            throw new SecurityException("无权使用该收货地址");
        }

        if (address.getDeleted() != null && address.getDeleted() != 0) {
            throw new IllegalStateException("收货地址已被删除");
        }

        return address;
    }

    /**
     * 创建订单
     */
    private OrderInfo createOrder(Long userId, Long sellerId, String orderNo,
                                 BigDecimal totalAmount, OrderItemData firstItem,
                                 UserAddress address, String remark) {
        OrderInfo order = new OrderInfo();
        order.setOrderNo(orderNo);
        order.setUserId(userId);
        order.setSellerId(sellerId);

        // 兼容旧字段（首件商品信息）
        order.setProductId(firstItem.getProductId());
        order.setProductName(firstItem.getProductName());
        order.setProductImage(firstItem.getProductImage());
        order.setProductSpec(firstItem.getProductSpec());
        order.setQuantity(firstItem.getQuantity());
        order.setUnitPrice(firstItem.getUnitPrice());

        order.setTotalAmount(totalAmount);
        order.setOrderStatus(0); // 待付款
        order.setAddressId(address.getId());
        order.setRemark(remark);
        order.setCreateTime(LocalDateTime.now());
        order.setUpdateTime(LocalDateTime.now());
        order.setDeleted(0);
        order.setOrderType(1); // 商品订单

        // 收货地址信息JSON存储
        try {
            Map<String, Object> receiverInfo = new LinkedHashMap<>();
            receiverInfo.put("name", address.getName());
            receiverInfo.put("phone", address.getPhone());
            receiverInfo.put("province", address.getProvince());
            receiverInfo.put("city", address.getCity());
            receiverInfo.put("area", address.getArea());
            receiverInfo.put("address", address.getAddress());
            order.setReceiverInfo(objectMapper.writeValueAsString(receiverInfo));
        } catch (Exception e) {
            log.warn("[支付准备] 写入收货人信息失败，订单号：{}，地址ID：{}", orderNo, address.getId(), e);
        }

        orderInfoMapper.insert(order);
        return order;
    }

    /**
     * 创建订单项并扣减库存
     */
    private void createOrderItemsAndDeductInventory(String orderNo, List<OrderItemData> orderItemDataList,
                                                   Map<Long, Product> productMap,
                                                   Map<String, ProductSpec> specMap) {
        for (OrderItemData itemData : orderItemDataList) {
            Product product = productMap.get(itemData.getProductId());

            if (StrUtil.isNotBlank(itemData.getProductSpec())) {
                ProductSpec spec = specMap.get(itemData.getCartItemId() + "_" + itemData.getProductId());
                if (spec == null || spec.getStock() == null || spec.getStock() < itemData.getQuantity()) {
                    throw new IllegalStateException("商品规格库存不足，扣减失败：" + product.getName());
                }
                int deductResult = productSpecMapper.deductStock(spec.getId(), itemData.getQuantity());
                if (deductResult <= 0) {
                    throw new IllegalStateException("商品规格库存不足，扣减失败：" + product.getName());
                }
            } else {
                if (product.getInventory() == null || product.getInventory() < itemData.getQuantity()) {
                    throw new IllegalStateException("商品库存不足，扣减失败：" + product.getName());
                }
                int deductResult = productMapper.deductInventory(product.getId(), itemData.getQuantity());
                if (deductResult <= 0) {
                    throw new IllegalStateException("商品库存不足，扣减失败：" + product.getName());
                }
                eventPublisher.publishEvent(new ShopStatProductChangedEvent(
                        product.getCreateUserId(), product.getId(), 0L, 0L,
                        Integer.valueOf(1).equals(product.getStatus())));
            }

            // 创建订单项
            OrderItem orderItem = new OrderItem();
            orderItem.setOrderNo(orderNo);
            orderItem.setProductId(itemData.getProductId());
            orderItem.setProductName(itemData.getProductName());
            orderItem.setProductImage(itemData.getProductImage());
            orderItem.setProductSpec(itemData.getProductSpec());
            orderItem.setQuantity(itemData.getQuantity());
            orderItem.setUnitPrice(itemData.getUnitPrice());
            orderItem.setTotalAmount(itemData.getTotalAmount());
            orderItem.setCreateTime(LocalDateTime.now());
            orderItem.setDeleted(0);

            orderItemMapper.insert(orderItem);
        }
    }

    /**
     * 创建支付订单
     */
    private PaymentOrder createPaymentOrder(String payOrderNo, String bizOrderNo,
                                           Long userId, Long merchantId, BigDecimal amount,
                                           String payMethod, String payScene, String clientIp) {
        PaymentOrder paymentOrder = new PaymentOrder();
        paymentOrder.setPayOrderNo(payOrderNo);
        paymentOrder.setBizOrderNo(bizOrderNo);
        paymentOrder.setUserId(userId);
        paymentOrder.setMerchantId(merchantId);
        paymentOrder.setPaymentAmount(amount);
        paymentOrder.setActualAmount(amount);
        paymentOrder.setCurrency("CNY");
        paymentOrder.setPayMethod(payMethod);
        paymentOrder.setPayScene(payScene);
        paymentOrder.setPayStatus(1); // 待支付
        paymentOrder.setSubject("购物车结算");
        paymentOrder.setBody("订单号：" + bizOrderNo);
        paymentOrder.setClientIp(clientIp);
        paymentOrder.setExpireTime(LocalDateTime.now().plusHours(2)); // 2小时过期
        paymentOrder.setCallbackCount(0);
        paymentOrder.setCreateTime(LocalDateTime.now());
        paymentOrder.setUpdateTime(LocalDateTime.now());

        paymentOrderMapper.insert(paymentOrder);
        return paymentOrder;
    }

    /**
     * 生成支付签名
     */
    private PaymentPrepareResponseDTO.PaymentParams generatePaymentSignature(
            String payOrderNo, BigDecimal amount, String channel, String subject) {
        try {
            // 构建支付参数
            Map<String, Object> params = new HashMap<>();
            params.put("payOrderNo", payOrderNo);
            params.put("amount", amount.toString());
            params.put("subject", subject);
            params.put("timestamp", String.valueOf(System.currentTimeMillis() / 1000));
            params.put("nonce", RandomUtil.randomString(32));

            // 生成签名
            String signature = paymentSignatureService.generateSignature(channel, params);

            // 构建响应参数
            return PaymentPrepareResponseDTO.PaymentParams.builder()
                    .timeStamp(params.get("timestamp").toString())
                    .nonceStr(params.get("nonce").toString())
                    .packageValue("prepay_id=" + payOrderNo) // 实际应该是预支付ID
                    .signType("RSA")
                    .paySign(signature)
                    .extra(Collections.singletonMap("payOrderNo", payOrderNo))
                    .build();

        } catch (Exception e) {
            log.error("[支付准备] 生成支付签名失败，支付订单号：{}", payOrderNo, e);
            throw new RuntimeException("生成支付签名失败：" + e.getMessage(), e);
        }
    }

    /**
     * 清空购物车项
     */
    private void clearCartItems(List<Long> cartItemIds) {
        if (cartItemIds != null && !cartItemIds.isEmpty()) {
            int deletedCount = shoppingCartMapper.deleteBatchIds(cartItemIds);
            log.info("[支付准备] 清空购物车项，预期：{}，实际：{}", cartItemIds.size(), deletedCount);
        }
    }

    /**
     * 生成订单号
     */
    private String generateOrderNo() {
        return "O" + System.currentTimeMillis() + RandomUtil.randomInt(1000, 9999);
    }

    /**
     * 生成支付订单号
     */
    private String generatePayOrderNo() {
        return "P" + System.currentTimeMillis() + RandomUtil.randomInt(1000, 9999);
    }

    /**
     * 获取商品图片
     */
    private String getProductImage(Product product, ProductSpec spec) {
        // 优先使用规格图片
        if (spec != null && StrUtil.isNotBlank(spec.getImage())) {
            try {
                List<String> images = objectMapper.readValue(
                        spec.getImage(),
                        objectMapper.getTypeFactory().constructCollectionType(List.class, String.class));
                if (!images.isEmpty()) {
                    return images.get(0);
                }
            } catch (Exception e) {
                log.warn("解析规格图片失败：{}", spec.getImage(), e);
            }
        }

        // 使用商品主图
        if (StrUtil.isNotBlank(product.getImageList())) {
            return product.getImageList().split(",")[0];
        }

        return null;
    }

    /**
     * 订单项数据（内部使用）
     */
    @lombok.Data
    @lombok.Builder
    private static class OrderItemData {
        private Long cartItemId;
        private Long productId;
        private String productName;
        private String productImage;
        private String productSpec;
        private Integer quantity;
        private BigDecimal unitPrice;
        private BigDecimal totalAmount;
    }
}
