package com.example.ht.order.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.DateUnit;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;

import java.util.Map;
import java.util.Arrays;
import java.util.ArrayList;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.commission.service.CommissionService;
import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.dto.OrderCreateDTO;
import com.example.ht.dto.OrderCreateResponseDTO;
import com.example.ht.dto.OrderDetailDTO;
import com.example.ht.dto.OrderListQueryDTO;
import com.example.ht.dto.OrderRefundDTO;
import com.example.ht.entity.OrderInfo;
import com.example.ht.entity.OrderItem;
import com.example.ht.entity.UserAddress;
import com.example.ht.enums.OrderStatus;
import com.example.ht.enums.OrderType;
import com.example.ht.exception.BusinessException;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.mapper.OrderItemMapper;
import com.example.ht.mapper.OrderPackageItemMapper;
import com.example.ht.mapper.OrderPackageMapper;
import com.example.ht.mapper.UserAddressMapper;
import com.example.ht.newdata.entity.AdminPackage;
import com.example.ht.newdata.entity.AdminPackageCard;
import com.example.ht.newdata.service.AdminPackageCardService;
import com.example.ht.newdata.service.AdminPackageService;
import com.example.ht.membership.util.AgentPriceUtil;
import com.example.ht.order.service.MiniAppOrderService;
import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ProductSpec;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.mapper.ProductSpecMapper;
import com.example.ht.product.repository.ProductDeliveryTemplateBindingRepository;
import com.example.ht.shopstat.event.ShopStatProductChangedEvent;
import com.example.ht.push.service.PushNotificationService;
import com.example.ht.security.OrderIdentityCryptoService;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.service.WalletService;
import com.example.ht.user.entity.DeliveryTemplate;
import com.example.ht.user.entity.ShippingArea;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.user.service.DeliveryTemplateService;
import com.example.ht.user.service.ShippingAreaService;
import com.example.ht.user.service.UserSettingsService;
import com.example.ht.entity.RefundOrder;
import com.example.ht.mapper.RefundOrderMapper;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 小程序订单Service实现类
 * 直接实现小程序用户端的订单业务逻辑
 *
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Service("miniAppOrderService")
@RequiredArgsConstructor
public class MiniAppOrderServiceImpl implements MiniAppOrderService {

    // 注入CommissionService（使用@Autowired避免循环依赖）
    @Autowired(required = false)
    @Lazy
    private CommissionService commissionService;

    @Autowired(required = false)
    private WalletService walletService;

    private final OrderInfoMapper orderInfoMapper;
    private final ProductMapper productMapper;
    private final UserMapper userMapper;
    private final OrderItemMapper orderItemMapper;
    private final UserAddressMapper userAddressMapper;
    private static final ObjectMapper JSON = new ObjectMapper();
    private final OrderPackageMapper orderPackageMapper;
    private final OrderPackageItemMapper orderPackageItemMapper;
    private final ProductSpecMapper productSpecMapper;
    private final RefundOrderMapper refundOrderMapper;
    private final PaymentOrderMapper paymentOrderMapper;
    private final DeliveryTemplateService deliveryTemplateService;
    private final ProductDeliveryTemplateBindingRepository productDeliveryTemplateBindingRepository;
    private final ShippingAreaService shippingAreaService;
    private final UserSettingsService userSettingsService;
    private final ApplicationEventPublisher eventPublisher;
    private final OrderIdentityCryptoService orderIdentityCryptoService;
    private final com.example.ht.user.service.PickupPointService pickupPointService;

    @Autowired
    private com.example.ht.marketing.service.MarketingQuoteService marketingQuoteService;
    @Autowired
    private com.example.ht.marketing.service.MarketingOrderBindingService marketingOrderBindingService;

    @Autowired
    private com.example.ht.product.service.ProductPriceService productPriceService;

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final AdminPackageService packageService;
    private final AdminPackageCardService packageCardService;

    @Autowired(required = false)
    private PushNotificationService pushNotificationService;

    @Autowired(required = false)
    private com.example.ht.doc.service.SysDocService sysDocService;

    @Autowired
    private com.example.ht.newdata.service.SystemConfigService systemConfigService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderCreateResponseDTO createOrder(Long userId, OrderCreateDTO dto) {
        try {
            log.info("用户{}创建订单，订单项数量:{}", userId, dto.getItems().size());

            // 验证订单项数量
            if (dto.getItems().isEmpty()) {
                throw new BusinessException(400, "订单项不能为空");
            }

            com.example.ht.marketing.dto.MarketingQuote marketingGoodsQuote = isMarketingRequest(dto)
                    ? marketingQuoteService.quote(userId, dto, BigDecimal.ZERO) : null;

            // 支持多商品：遍历校验、同卖家校验、汇总金额
            BigDecimal totalAmount = BigDecimal.ZERO;
            Long sellerId = null;
            String firstProductName = null;
            String firstProductImage = null;
            Long firstProductId = null;
            String firstProductSpec = null;
            List<ShippingItem> shippingItems = new ArrayList<>();

            if (dto.getOrderType() == OrderType.PRODUCT.getCode()) {
                for (OrderCreateDTO.OrderItemDTO item : dto.getItems()) {
                    // 1. 验证商品信息
                    Product product = productMapper.selectById(item.getProductId());
                    if (product == null) {
                        throw new BusinessException(400, "商品不存在");
                    }
                    if (product.getStatus() != 1) {
                        throw new BusinessException(400, "商品已下架");
                    }
                    // 卖家一致性校验（同店铺下单）
                    if (sellerId == null) {
                        sellerId = product.getCreateUserId();
                    } else if (!sellerId.equals(product.getCreateUserId())) {
                        throw new BusinessException(400, "请分店铺分别下单");
                    }
                    // 2. 检查库存（null 或不足一律拦截）
                    if (product.getInventory() == null || product.getInventory() < item.getQuantity()) {
                        throw new BusinessException(400, "商品库存不足");
                    }
                    // 3. 验证价格（防止前端篡改）
                    BigDecimal itemPrice = new BigDecimal(item.getPrice());
                    BigDecimal expectedPrice = marketingGoodsQuote == null
                            ? productPriceService.resolvePurchasePrice(product, userId, item.getProductSpec())
                            : marketingGoodsQuote.getItems().get(shippingItems.size()).getUnitPrice();

                    if (marketingGoodsQuote != null) {
                        expectedPrice = marketingGoodsQuote.getItems().get(shippingItems.size()).getUnitPrice();
                        itemPrice = expectedPrice;
                    }
                    // 比较价格（允许0.01的误差，避免浮点数精度问题）
                    BigDecimal priceDiff = itemPrice.subtract(expectedPrice).abs();
                    if (priceDiff.compareTo(new BigDecimal("0.01")) > 0) {
                        log.warn("价格不匹配: 前端传递={}, 后端期望={}, 商品ID={}", itemPrice, expectedPrice, product.getId());
                        throw new BusinessException(400, "商品价格已变更，请刷新重试");
                    }
                    // 4. 累计总金额
                    totalAmount = totalAmount.add(itemPrice.multiply(new BigDecimal(item.getQuantity())));
                    shippingItems.add(new ShippingItem(product, item, expectedPrice));
                    // 记录首个商品信息，用于兼容旧字段
                    if (firstProductId == null) {
                        firstProductId = product.getId();
                        firstProductName = product.getName();
                        firstProductImage = StrUtil.isNotBlank(product.getImageList()) ? product.getImageList().split(",")[0] : null;
                        firstProductSpec = item.getProductSpec();
                    }
                }
            } else {
                OrderCreateDTO.OrderItemDTO firstItem = CollectionUtil.getFirst(dto.getItems());
                sellerId = 0L;
                if (firstItem != null) {
                    if (dto.getOrderType() == OrderType.MEMBERSHIP.getCode()) {
                        // 会员套餐订单
                        AdminPackage adminPackage = packageService.getById(firstItem.getProductId());
                        if (adminPackage == null) {
                            throw new BusinessException(400, "会员套餐不存在，ID: " + firstItem.getProductId());
                        }
                        if (adminPackage.getStatus() != 1) {
                            throw new BusinessException(400, "该会员套餐已下架");
                        }
                        firstProductId = firstItem.getProductId();
                        firstProductName = adminPackage.getPackageName();
                        totalAmount = adminPackage.getPrice().multiply(BigDecimal.valueOf(firstItem.getQuantity()));
                    } else if (dto.getOrderType() == OrderType.AGENT.getCode()) {
                        // 代理商套餐订单
                        AdminPackageCard packageCard = packageCardService.getById(firstItem.getProductId());
                        if (packageCard == null) {
                            throw new BusinessException(400, "代理商套餐不存在，ID: " + firstItem.getProductId());
                        }
                        firstProductId = firstItem.getProductId();
                        firstProductName = packageCard.getPackageName();
                        BigDecimal salePrice = AgentPriceUtil.requireActivityPrice(packageCard, "代理商套餐下单");
                        totalAmount = salePrice.multiply(BigDecimal.valueOf(firstItem.getQuantity()));
                    } else if (dto.getOrderType() == OrderType.CARD_PURCHASE.getCode()) {
                        // 会员卡密购买订单
                        AdminPackage adminPackage = packageService.getById(firstItem.getProductId());
                        if (adminPackage == null) {
                            throw new BusinessException(400, "会员套餐不存在，ID: " + firstItem.getProductId());
                        }
                        if (adminPackage.getStatus() != 1) {
                            throw new BusinessException(400, "该会员套餐已下架");
                        }
                        firstProductId = firstItem.getProductId();
                        firstProductName = adminPackage.getPackageName();
                        totalAmount = adminPackage.getPrice().multiply(BigDecimal.valueOf(firstItem.getQuantity()));
                    } else if (dto.getOrderType() == OrderType.AGENT_CARD_PURCHASE.getCode()) {
                        // 代理商卡密购买订单
                        AdminPackageCard packageCard = packageCardService.getById(firstItem.getProductId());
                        if (packageCard == null) {
                            throw new BusinessException(400, "代理商套餐不存在，ID: " + firstItem.getProductId());
                        }
                        firstProductId = firstItem.getProductId();
                        firstProductName = packageCard.getPackageName();
                        BigDecimal salePrice = AgentPriceUtil.requireActivityPrice(packageCard, "代理商卡密下单");
                        totalAmount = salePrice.multiply(BigDecimal.valueOf(firstItem.getQuantity()));
                    }
                } else {
                    throw new BusinessException(400, "订单项不能为空");
                }
            }

            // 5. 生成订单号
            String orderNo = "O" + System.currentTimeMillis() + RandomUtil.randomInt(1000, 9999);

            // 6. 创建订单
            OrderInfo order = new OrderInfo();
            order.setOrderNo(orderNo);
            order.setOrderType(dto.getOrderType());
            order.setUserId(userId);
            order.setSellerId(sellerId == null ? 0L : sellerId);
            // 兼容旧字段（首件）
            order.setProductId(firstProductId);
            order.setProductName(firstProductName);
            order.setProductImage(firstProductImage);
            order.setProductSpec(firstProductSpec);
            // 数量与单价字段不再用于汇总，保留首件信息
            if (!dto.getItems().isEmpty()) {
                OrderCreateDTO.OrderItemDTO first = dto.getItems().get(0);
                order.setQuantity(first.getQuantity());
                order.setUnitPrice(new BigDecimal(first.getPrice()));
            }
            order.setTotalAmount(totalAmount);
            // 运费由服务端根据收货地址、商品已选模板（未选则店铺默认模板）和商品数量/重量试算；
            // 客户端传入的 shippingFee 不参与最终金额计算。自提订单运费固定为 0。
            boolean isPickupOrder = OrderType.PRODUCT.getCode() == dto.getOrderType()
                    && "pickup".equals(dto.getDeliveryType());
            if (isPickupOrder) {
                requirePickupSupport(sellerId, shippingItems);
            }
            BigDecimal shippingFee = OrderType.PRODUCT.getCode() == dto.getOrderType()
                    ? (isPickupOrder ? BigDecimal.ZERO : calculateShippingFee(userId, sellerId, shippingItems, dto.getAddressId()))
                    : BigDecimal.ZERO;
            // 只要订单中任一商品所选模板（未单独选择则店铺默认模板）启用实名，整笔订单均必须填写。
            boolean identityRequired = dto.getOrderType() == OrderType.PRODUCT.getCode()
                    && requiresBuyerIdentity(sellerId, shippingItems);
            order.setShippingFee(shippingFee);
            // 总金额加上运费
            if (shippingFee.compareTo(BigDecimal.ZERO) > 0) {
                order.setTotalAmount(totalAmount.add(shippingFee));
            }
            com.example.ht.marketing.dto.MarketingQuote marketingFinalQuote = marketingGoodsQuote == null ? null
                    : marketingQuoteService.quote(userId, dto, shippingFee);
            if (marketingFinalQuote != null) {
                order.setTotalAmount(marketingFinalQuote.getTotalAmount());
                com.example.ht.marketing.dto.MarketingQuote.Item first = marketingFinalQuote.getItems().get(0);
                order.setUnitPrice(first.getAmount().divide(BigDecimal.valueOf(first.getQuantity()), 2, RoundingMode.HALF_UP));
            }
            order.setOrderStatus(OrderStatus.WAIT_PAY.getCode()); // 待付款
            order.setAddressId(dto.getAddressId());
            order.setDeliveryType(isPickupOrder ? "pickup" : "express");
            if (isPickupOrder) {
                com.example.ht.user.entity.PickupPoint pickupPoint =
                        pickupPointService.getByIdAndUser(sellerId, dto.getPickupPointId());
                if (pickupPoint == null) {
                    throw new BusinessException(400, "提货点不存在或非法");
                }
                Map<String, Object> deliveryOptions = resolveDeliveryOptions(sellerId, shippingItems);
                boolean needContact = Boolean.TRUE.equals(deliveryOptions.get("pickupNeedContact"));
                if (needContact && (StrUtil.isBlank(dto.getPickupContactName()) || StrUtil.isBlank(dto.getPickupContactPhone()))) {
                    throw new BusinessException(400, "该商品自提需要填写客户姓名和手机号");
                }
                order.setPickupPointId(dto.getPickupPointId());
                order.setPickupPointName(pickupPoint.getName());
                String fullAddr = StrUtil.nullToEmpty(pickupPoint.getProvince())
                        + StrUtil.nullToEmpty(pickupPoint.getCity())
                        + StrUtil.nullToEmpty(pickupPoint.getArea())
                        + StrUtil.nullToEmpty(pickupPoint.getAddress());
                order.setPickupPointAddress(fullAddr);
                order.setPickupPointPhone(pickupPoint.getPhone());
                order.setPickupWarehouseName(StrUtil.isNotBlank(pickupPoint.getWarehouseName())
                        ? pickupPoint.getWarehouseName() : pickupPoint.getName());
                String verifyCode = pickupPoint.getVerifyCode();
                if (StrUtil.isBlank(verifyCode)) {
                    verifyCode = String.valueOf((int) (Math.random() * 900000) + 100000);
                }
                order.setPickupVerifyCode(verifyCode);
                order.setPickupLatitude(pickupPoint.getLatitude());
                order.setPickupLongitude(pickupPoint.getLongitude());
                order.setPickupVerified(0);
                order.setPickupContactName(dto.getPickupContactName());
                order.setPickupContactPhone(dto.getPickupContactPhone());
            }
            order.setRemark(dto.getBuyerRemark());
            order.setIdentityRequired(identityRequired ? 1 : 0);
            if (identityRequired) {
                BuyerIdentity buyerIdentity = requireBuyerIdentity(dto);
                order.setBuyerRealName(buyerIdentity.realName);
                order.setBuyerIdCardCiphertext(orderIdentityCryptoService.encrypt(buyerIdentity.idCard));
            }
            order.setCreateTime(LocalDateTime.now());
            order.setUpdateTime(LocalDateTime.now());
            order.setDeleted(0);

            // 收货地址/提货点信息获取与JSON存储
            try {
                if (isPickupOrder) {
                    java.util.Map<String, Object> rec = new java.util.LinkedHashMap<>();
                    rec.put("name", order.getPickupContactName());
                    rec.put("phone", order.getPickupContactPhone());
                    rec.put("pickup", true);
                    rec.put("address", order.getPickupPointAddress());
                    rec.put("pickupPointName", order.getPickupPointName());
                    rec.put("warehouseName", order.getPickupWarehouseName());
                    order.setReceiverInfo(JSON.writeValueAsString(rec));
                } else {
                    UserAddress addr = userAddressMapper.selectById(dto.getAddressId());
                    if (addr != null && addr.getUserId().equals(userId)) {
                        java.util.Map<String, Object> rec = new java.util.LinkedHashMap<>();
                        rec.put("name", addr.getName());
                        rec.put("phone", addr.getPhone());
                        rec.put("province", addr.getProvince());
                        rec.put("city", addr.getCity());
                        rec.put("area", addr.getArea());
                        rec.put("address", addr.getAddress());
                        order.setReceiverInfo(JSON.writeValueAsString(rec));
                    }
                }
            } catch (Exception e) {
                log.warn("写入收货/提货信息失败 orderNo={}, err={}", orderNo, e.getMessage());
            }

            orderInfoMapper.insert(order);
            if (marketingFinalQuote != null) {
                marketingOrderBindingService.bind(orderNo, userId, dto, marketingFinalQuote);
            }

            int marketingItemIndex = 0;
            // 7. 写入订单项 & 原子扣减库存
            if (dto.getOrderType() == OrderType.PRODUCT.getCode()) {
                for (OrderCreateDTO.OrderItemDTO item : dto.getItems()) {
                    Product product = productMapper.selectById(item.getProductId());
                    BigDecimal itemPrice = new BigDecimal(item.getPrice());

                    // 原子扣减库存（null/不足直接失败）
                    if (product != null && (product.getInventory() == null || product.getInventory() < item.getQuantity())) {
                        throw new BusinessException(400, "商品 " + product.getName() + " 库存不足，请重新下单");
                    }
                    if (product != null && product.getInventory() != null && product.getInventory() > 0) {
                        int deductResult = productMapper.deductInventory(product.getId(), item.getQuantity());
                        if (deductResult <= 0) {
                            throw new BusinessException(400, "商品 " + product.getName() + " 库存不足，请重新下单");
                        }
                        eventPublisher.publishEvent(new ShopStatProductChangedEvent(
                                product.getCreateUserId(), product.getId(), 0L, 0L,
                                Integer.valueOf(1).equals(product.getStatus())));
                    }

                    // ✅ 生产级修复: 扣减规格库存（如果有规格信息）
                    if (StrUtil.isNotBlank(item.getProductSpec())) {
                        try {
                            // 解析规格字符串，格式如："黑色 / 36"
                            String[] specParts = item.getProductSpec().split(" / ");
                            if (specParts.length >= 2) {
                                String specValue = specParts[0].trim();
                                String subSpecValue = specParts[1].trim();

                                // 查询对应的规格
                                ProductSpec productSpec = productSpecMapper.selectByProductIdAndSpecValues(
                                        product.getId(), specValue, subSpecValue);

                                if (productSpec != null) {
                                    if (productSpec.getStock() == null || productSpec.getStock() < item.getQuantity()) {
                                        throw new BusinessException(400,
                                                String.format("商品 %s 规格 [%s / %s] 库存不足，请重新下单",
                                                        product.getName(), specValue, subSpecValue));
                                    }
                                    if (productSpec.getStock() > 0) {
                                        int specDeductResult = productSpecMapper.deductStock(
                                                productSpec.getId(), item.getQuantity());

                                        if (specDeductResult <= 0) {
                                            throw new BusinessException(400,
                                                    String.format("商品 %s 规格 [%s / %s] 库存不足，请重新下单",
                                                            product.getName(), specValue, subSpecValue));
                                        }

                                        log.info("订单{}扣减规格库存成功: 商品ID={}, 规格=[{} / {}], 数量={}",
                                                orderNo, product.getId(), specValue, subSpecValue, item.getQuantity());
                                    }
                                } else {
                                    log.warn("订单{}未找到匹配的规格: 商品ID={}, 规格=[{} / {}]",
                                            orderNo, product.getId(), specValue, subSpecValue);
                                }
                            } else {
                                log.warn("订单{}规格格式不正确: {}", orderNo, item.getProductSpec());
                            }
                        } catch (BusinessException e) {
                            throw e;
                        } catch (Exception e) {
                            log.error("订单{}扣减规格库存异常", orderNo, e);
                            // 规格库存扣减失败时抛出异常，触发事务回滚
                            throw new BusinessException(500, "扣减规格库存失败: " + e.getMessage());
                        }
                    }

                    // 获取商品图片：imageList → mainImage → imageDocIds 三级兜底
                    String productImage = "[]";
                    if (product != null) {
                        try {
                            String imageList = product.getImageList();

                            if (StrUtil.isNotBlank(imageList) && !"[]".equals(imageList.trim())) {
                                // 判断imageList是否已经是JSON格式
                                if (imageList.trim().startsWith("[")) {
                                    productImage = imageList;
                                } else {
                                    String[] images = imageList.split(",");
                                    cn.hutool.json.JSONArray imageArray = new cn.hutool.json.JSONArray();
                                    for (String img : images) {
                                        if (StrUtil.isNotBlank(img)) {
                                            imageArray.add(img.trim());
                                        }
                                    }
                                    productImage = imageArray.toString();
                                }
                            } else if (StrUtil.isNotBlank(product.getMainImage())) {
                                // imageList为空，使用mainImage兜底
                                productImage = "[\"" + product.getMainImage() + "\"]";
                            } else if (StrUtil.isNotBlank(product.getImageDocIds())
                                    && !"[]".equals(product.getImageDocIds().trim())) {
                                // 最终兜底：通过imageDocIds解析图片URL
                                if (sysDocService != null) {
                                    java.util.List<Long> docIds = JSONUtil.toList(
                                            JSONUtil.parseArray(product.getImageDocIds()), Long.class);
                                    if (!docIds.isEmpty()) {
                                        Map<Long, String> urlMap = sysDocService.resolveAccessUrlByIds(docIds);
                                        java.util.List<String> urls = new java.util.ArrayList<>();
                                        for (Long docId : docIds) {
                                            String url = urlMap.get(docId);
                                            if (StrUtil.isNotBlank(url)) urls.add(url);
                                        }
                                        if (!urls.isEmpty()) {
                                            productImage = JSONUtil.toJsonStr(urls);
                                        }
                                    }
                                }
                            }
                        } catch (Exception e) {
                            log.warn("处理商品图片失败，商品ID:{}, {}", product.getId(), e.getMessage());
                            if (StrUtil.isNotBlank(product.getImageList())) {
                                productImage = product.getImageList();
                            }
                        }
                    }

                    // 获取商品名称：name为空时使用description兜底
                    String productName = "未命名商品";
                    if (product != null) {
                        String name = product.getName();
                        if (StrUtil.isNotBlank(name)) {
                            productName = name;
                        } else if (StrUtil.isNotBlank(product.getDescription())) {
                            productName = product.getDescription();
                        }
                    }

                    // 创建订单项
                    OrderItem oi = new OrderItem();
                    oi.setOrderNo(orderNo);
                    oi.setProductId(product != null ? product.getId() : item.getProductId());
                    oi.setProductName(productName);
                    oi.setProductImage(productImage); // 使用每个商品自己的图片
                    oi.setProductSpec(item.getProductSpec());
                    oi.setQuantity(item.getQuantity());
                    oi.setUnitPrice(itemPrice);
                    oi.setTotalAmount(itemPrice.multiply(new BigDecimal(item.getQuantity())));
                    oi.setCreateTime(LocalDateTime.now());

                    // 填充交易快照字段
                    if (product != null) {
                        oi.setProductDesc(product.getDescription());
                        // 原价从规格价格或商品主价格获取
                        oi.setOriginalPrice(product.getPriceNum());
                        oi.setSellerId(product.getCreateUserId());
                        // 查询卖家信息
                        User seller = userMapper.selectById(product.getCreateUserId());
                        if (seller != null) {
                            oi.setSellerNickname(seller.getNickname());
                            oi.setSellerAvatar(seller.getAvatarUrl());
                        }
                    }

                    if (marketingFinalQuote != null) {
                        com.example.ht.marketing.dto.MarketingQuote.Item priced = marketingFinalQuote.getItems().get(marketingItemIndex++);
                        oi.setUnitPrice(priced.getAmount().divide(BigDecimal.valueOf(priced.getQuantity()), 2, RoundingMode.HALF_UP));
                        oi.setTotalAmount(priced.getAmount());
                    }
                    orderItemMapper.insert(oi);
                }
            }

            // 8. 构建响应
            OrderCreateResponseDTO response = new OrderCreateResponseDTO();
            response.setOrderNo(orderNo);
            response.setPayAmount(order.getTotalAmount().toString());
            response.setStatus("CREATED");
            response.setCreateTime(order.getCreateTime().format(FORMATTER));

            log.info("用户{}成功创建订单{}", userId, orderNo);
            return response;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("创建订单失败", e);
            throw new BusinessException(500, "创建订单失败: " + e.getMessage());
        }
    }

    @Override
    public OrderDetailDTO getOrderByNo(Long userId, String orderNo) {
        try {
            log.info("用户{}查询订单{}", userId, orderNo);

            OrderInfo order = orderInfoMapper.selectByOrderNo(orderNo);
            if (order == null) {
                throw new BusinessException(400, "订单不存在");
            }

            // 权限检查：买家或卖家都可以查看订单
            if (!order.getUserId().equals(userId) && !order.getSellerId().equals(userId)) {
                throw new BusinessException(403, "无权限查看此订单");
            }

            return convertToDetailDTO(order);

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("查询订单详情失败", e);
            throw new BusinessException(500, "查询订单详情失败: " + e.getMessage());
        }
    }

    @Override
    public OrderInfo getOrderByNoAndUserId(Long userId, String orderNo) {
        return orderInfoMapper.selectByOrderNoAndUserId(orderNo, userId);
    }

    @Override
    public PageResult<OrderDetailDTO> getOrderList(Long userId, OrderListQueryDTO queryDTO) {
        try {
            log.info("用户{}查询订单列表，查询类型:{}", userId, queryDTO.getQueryType());

            Page<OrderInfo> page = new Page<>(queryDTO.getPage(), queryDTO.getSize());
            IPage<OrderInfo> result;

            // 解析多状态参数
            List<Integer> statusList = null;
            if (queryDTO.getOrderStatusList() != null && !queryDTO.getOrderStatusList().isEmpty()) {
                statusList = Arrays.stream(queryDTO.getOrderStatusList().split(","))
                        .map(String::trim)
                        .map(Integer::parseInt)
                        .collect(Collectors.toList());
            }

            // ✅ 修复：根据 queryType 查询对应的订单
            if ("seller".equals(queryDTO.getQueryType())) {
                // 查询卖家订单（客户在我店铺下的订单）
                if (Boolean.TRUE.equals(queryDTO.getHasRefund())) {
                    // 退款中页签：查询有退款记录的订单
                    if (statusList != null && !statusList.isEmpty()) {
                        result = orderInfoMapper.selectBySellerIdWithRefundAndStatusList(page, userId, statusList);
                    } else {
                        result = orderInfoMapper.selectBySellerIdWithRefund(page, userId);
                    }
                } else if (Boolean.TRUE.equals(queryDTO.getIncludeRightsOrders())) {
                    // 待发货/已发货页签：商品订单按状态筛选 + 所有权益订单（已发货可附带自提完成）
                    result = orderInfoMapper.selectBySellerIdUnshipWithRights(
                            page, userId, queryDTO.getOrderStatus(), queryDTO.getIncludePickupCompleted());
                } else if (statusList != null && !statusList.isEmpty()) {
                    result = orderInfoMapper.selectBySellerIdWithStatusList(page, userId, statusList);
                } else {
                    result = orderInfoMapper.selectBySellerIdWithPage(
                            page, userId, queryDTO.getOrderStatus(), queryDTO.getIncludePickupCompleted());
                }
            } else {
                // 默认查询买家订单（我下的订单）
                if (Boolean.TRUE.equals(queryDTO.getHasRefund())) {
                    // 退款中页签：查询有退款记录的订单
                    if (statusList != null && !statusList.isEmpty()) {
                        result = orderInfoMapper.selectByUserIdWithRefundAndStatusList(page, userId, statusList);
                    } else {
                        result = orderInfoMapper.selectByUserIdWithRefund(page, userId);
                    }
                } else if (Boolean.TRUE.equals(queryDTO.getIncludeRightsOrders())) {
                    // 待发货/已发货页签：商品订单按状态筛选 + 所有权益订单（已发货可附带自提完成）
                    result = orderInfoMapper.selectByUserIdUnshipWithRights(
                            page, userId, queryDTO.getOrderStatus(), queryDTO.getIncludePickupCompleted());
                } else if (statusList != null && !statusList.isEmpty()) {
                    result = orderInfoMapper.selectByUserIdWithStatusList(page, userId, statusList);
                } else {
                    result = orderInfoMapper.selectByUserIdWithPage(
                            page, userId, queryDTO.getOrderStatus(), queryDTO.getIncludePickupCompleted());
                }
            }

            List<OrderInfo> orders = result.getRecords();
            if (orders.isEmpty()) {
                return new PageResult<>(
                        java.util.Collections.emptyList(),
                        result.getTotal(),
                        result.getCurrent(),
                        result.getSize()
                );
            }

            // ===== 批量预查询关联数据，避免 N+1 问题 =====

            List<String> orderNos = orders.stream().map(OrderInfo::getOrderNo).collect(Collectors.toList());

            // 1. 批量查询订单项
            List<OrderItem> allItems = orderItemMapper.selectByOrderNos(orderNos);
            Map<String, List<OrderItem>> itemsByOrderNo = allItems.stream()
                    .collect(Collectors.groupingBy(OrderItem::getOrderNo));

            // 2. 批量查询退款单
            com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<RefundOrder> refundWrapper =
                    new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<>();
            refundWrapper.in("biz_order_no", orderNos).orderByDesc("create_time");
            List<RefundOrder> allRefunds = refundOrderMapper.selectList(refundWrapper);
            // 每个订单取最新的退款单
            Map<String, RefundOrder> refundByOrderNo = new java.util.LinkedHashMap<>();
            for (RefundOrder r : allRefunds) {
                refundByOrderNo.putIfAbsent(r.getBizOrderNo(), r);
            }

            // 3. 批量查询用户信息（买家+卖家，去重）
            java.util.Set<Long> userIds = new java.util.HashSet<>();
            for (OrderInfo o : orders) {
                if (o.getUserId() != null) userIds.add(o.getUserId());
                if (o.getSellerId() != null) userIds.add(o.getSellerId());
            }
            Map<Long, User> userMap = java.util.Collections.emptyMap();
            if (!userIds.isEmpty()) {
                userMap = userMapper.selectBatchIds(userIds).stream()
                        .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));
            }

            // 4. 收集需要补全图片的商品ID
            java.util.Set<Long> needFixProductIds = new java.util.HashSet<>();
            for (List<OrderItem> itemList : itemsByOrderNo.values()) {
                for (OrderItem it : itemList) {
                    if (it.getProductId() != null &&
                            (StrUtil.isBlank(it.getProductName()) ||
                             StrUtil.isBlank(it.getProductImage()) || "[]".equals(it.getProductImage()))) {
                        needFixProductIds.add(it.getProductId());
                    }
                }
            }
            Map<Long, Product> productFixMap = java.util.Collections.emptyMap();
            if (!needFixProductIds.isEmpty()) {
                productFixMap = productMapper.selectBatchIds(needFixProductIds).stream()
                        .collect(Collectors.toMap(Product::getId, p -> p, (a, b) -> a));
            }

            // ===== 使用预查询数据进行转换 =====
            final Map<Long, User> finalUserMap = userMap;
            final Map<Long, Product> finalProductFixMap = productFixMap;

            List<OrderDetailDTO> orderList = orders.stream()
                    .map(order -> convertToListDTO(order,
                            itemsByOrderNo.getOrDefault(order.getOrderNo(), java.util.Collections.emptyList()),
                            refundByOrderNo.get(order.getOrderNo()),
                            finalUserMap,
                            finalProductFixMap))
                    .collect(Collectors.toList());

            return new PageResult<>(
                    orderList,
                    result.getTotal(),
                    result.getCurrent(),
                    result.getSize()
            );

        } catch (Exception e) {
            log.error("查询订单列表失败", e);
            throw new BusinessException(500, "查询订单列表失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelOrder(Long userId, String orderNo, String reason) {
        try {
            log.info("用户{}取消订单{}，原因:{}", userId, orderNo, reason);

            OrderInfo order = orderInfoMapper.selectByOrderNo(orderNo);
            if (order == null) {
                throw new BusinessException(400, "订单不存在");
            }

            // 权限检查
            if (!order.getUserId().equals(userId)) {
                throw new BusinessException(403, "无权限操作此订单");
            }

            // 状态检查：只有待付款的订单可以取消
            if (order.getOrderStatus() != OrderStatus.WAIT_PAY.getCode()) {
                throw new BusinessException(400, "订单状态不允许取消");
            }

            // 更新订单状态
            order.setOrderStatus(OrderStatus.CANCELED.getCode()); // 已取消
            order.setCancelTime(LocalDateTime.now());
            order.setCancelReason(reason);
            order.setUpdateTime(LocalDateTime.now());
            orderInfoMapper.updateById(order);

            // 恢复库存（支持多商品订单）
            List<OrderItem> orderItems = orderItemMapper.selectByOrderNo(orderNo);
            for (OrderItem item : orderItems) {
                // 回滚主表库存
                int rollbackResult = productMapper.rollbackInventory(item.getProductId(), item.getQuantity());
                if (rollbackResult > 0) {
                    Product product = productMapper.selectById(item.getProductId());
                    if (product != null) {
                        eventPublisher.publishEvent(new ShopStatProductChangedEvent(
                                product.getCreateUserId(), product.getId(), 0L, 0L,
                                Integer.valueOf(1).equals(product.getStatus())));
                    }
                    log.info("订单{}商品{}库存回滚成功，数量:{}", orderNo, item.getProductId(), item.getQuantity());
                } else {
                    log.warn("订单{}商品{}库存回滚失败", orderNo, item.getProductId());
                }

                // ✅ 生产级修复: 回滚规格库存（如果有规格信息）
                if (StrUtil.isNotBlank(item.getProductSpec())) {
                    try {
                        // 解析规格字符串
                        String[] specParts = item.getProductSpec().split(" / ");
                        if (specParts.length >= 2) {
                            String specValue = specParts[0].trim();
                            String subSpecValue = specParts[1].trim();

                            // 查询对应的规格
                            ProductSpec productSpec = productSpecMapper.selectByProductIdAndSpecValues(
                                    item.getProductId(), specValue, subSpecValue);

                            if (productSpec != null) {
                                // 原子回滚规格库存
                                int specRollbackResult = productSpecMapper.rollbackStock(
                                        productSpec.getId(), item.getQuantity());

                                if (specRollbackResult > 0) {
                                    log.info("订单{}规格库存回滚成功: 商品ID={}, 规格=[{} / {}], 数量={}",
                                            orderNo, item.getProductId(), specValue, subSpecValue, item.getQuantity());
                                } else {
                                    log.warn("订单{}规格库存回滚失败: 商品ID={}, 规格=[{} / {}]",
                                            orderNo, item.getProductId(), specValue, subSpecValue);
                                }
                            } else {
                                log.warn("订单{}回滚时未找到匹配的规格: 商品ID={}, 规格=[{} / {}]",
                                        orderNo, item.getProductId(), specValue, subSpecValue);
                            }
                        }
                    } catch (Exception e) {
                        log.error("订单{}回滚规格库存异常", orderNo, e);
                        // 回滚失败不影响取消流程，仅记录错误
                    }
                }
            }

            log.info("用户{}成功取消订单{}", userId, orderNo);
            return true;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("取消订单失败", e);
            throw new BusinessException(500, "取消订单失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean confirmReceive(Long userId, String orderNo) {
        try {
            log.info("用户{}确认收货，订单号:{}", userId, orderNo);

            OrderInfo order = orderInfoMapper.selectByOrderNo(orderNo);
            if (order == null) {
                throw new BusinessException(400, "订单不存在");
            }

            // 权限检查
            if (!order.getUserId().equals(userId)) {
                throw new BusinessException(403, "无权限操作此订单");
            }

            // 状态检查：只有待收货的订单可以确认收货
            if (order.getOrderStatus() != OrderStatus.WAIT_RECEIVE.getCode()) {
                throw new BusinessException(400, "订单状态不允许确认收货");
            }

            // 更新订单状态
            order.setOrderStatus(OrderStatus.COMPLETED.getCode()); // 已完成
            order.setReceiveTime(LocalDateTime.now());
            order.setUpdateTime(LocalDateTime.now());
            orderInfoMapper.updateById(order);

            log.info("用户{}成功确认收货，订单号:{}", userId, orderNo);

            // 【新增】订单完成后计算推荐佣金
            if (commissionService != null) {
                try {
                    commissionService.calculateOrderCommission(
                            orderNo,
                            order.getUserId(),
                            order.getTotalAmount());
                    log.info("订单 {} 佣金计算完成", orderNo);
                } catch (Exception e) {
                    log.error("订单 {} 佣金计算失败: {}", orderNo, e.getMessage(), e);
                    // 佣金计算失败不影响订单完成流程
                }
            }

            // 【新增】发送订单完成通知
            if (pushNotificationService != null) {
                try {
                    // 通知买家
                    pushNotificationService.sendOrderNotification(order.getUserId(), orderNo, order.getOrderStatus());
                    // 通知卖家
                    pushNotificationService.sendOrderNotification(order.getSellerId(), orderNo, order.getOrderStatus());
                } catch (Exception e) {
                    log.error("发送订单通知失败: {}", orderNo, e);
                }
            }

            return true;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("确认收货失败", e);
            throw new BusinessException(500, "确认收货失败: " + e.getMessage());
        }
    }

    @Override
    public Long countUserOrders(Long userId, Integer orderStatus) {
        try {
            return orderInfoMapper.countByUserIdAndStatus(userId, orderStatus);
        } catch (Exception e) {
            log.error("统计用户订单数量失败", e);
            return 0L;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean buyerShipReturn(Long userId, String orderNo, String logisticsCompany, String trackingNo, String returnAddress) {
        try {
            log.info("买家{}填写退货物流，订单号:{}, 物流公司:{}, 单号:{}", userId, orderNo, logisticsCompany, trackingNo);

            // 验证参数
            if (StrUtil.isBlank(orderNo)) {
                throw new BusinessException(400, "订单号不能为空");
            }
            if (StrUtil.isBlank(logisticsCompany)) {
                throw new BusinessException(400, "物流公司不能为空");
            }
            if (StrUtil.isBlank(trackingNo)) {
                throw new BusinessException(400, "快递单号不能为空");
            }

            // 查询订单
            OrderInfo order = orderInfoMapper.selectByOrderNo(orderNo);
            if (order == null) {
                throw new BusinessException(400, "订单不存在");
            }

            // 权限检查：只有买家可以填写退货物流
            if (!order.getUserId().equals(userId)) {
                throw new BusinessException(403, "无权限操作此订单");
            }

            // 状态检查：只有"待买家退货"(10)的订单可以填写退货物流
            if (order.getOrderStatus() != OrderStatus.WAIT_BUYER_RETURN.getCode()) {
                throw new BusinessException(400, "当前订单状态不允许填写退货物流");
            }

            // 保存退货物流信息到 remark 字段
            try {
                JSONObject remarkJson = new JSONObject();
                if (order.getRemark() != null && !order.getRemark().isEmpty()) {
                    remarkJson = JSONUtil.parseObj(order.getRemark());
                }

                // 保存退货物流信息
                remarkJson.set("returnLogisticsCompany", logisticsCompany);
                remarkJson.set("returnTrackingNo", trackingNo);
                remarkJson.set("returnShipTime", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
                if (returnAddress != null && !returnAddress.isEmpty()) {
                    remarkJson.set("returnAddress", returnAddress);
                }

                order.setRemark(remarkJson.toString());
            } catch (Exception e) {
                log.error("保存退货物流信息到remark失败", e);
                throw new BusinessException(500, "保存退货物流信息失败");
            }

            // 更新订单状态为"待卖家收货"(11)
            order.setOrderStatus(OrderStatus.WAIT_SELLER_CONFIRM.getCode());
            order.setUpdateTime(LocalDateTime.now());
            orderInfoMapper.updateById(order);

            log.info("买家{}成功填写退货物流，订单号:{}, 状态已更新为'待卖家收货'(11)", userId, orderNo);
            return true;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("买家填写退货物流失败", e);
            throw new BusinessException(500, "填写退货物流失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean refundOrder(Long userId, OrderRefundDTO dto) {
        try {
            String orderNo = dto.getOrderNo();
            String reason = dto.getReason();
            String amount = dto.getAmount();
            String refundType = dto.getRefundType();
            String description = dto.getDescription();
            String proofImages = dto.getProofImages();

            log.info("用户{}申请退款，订单号:{}, 金额:{}, 类型:{}, 原因:{}, 凭证图片:{}",
                    userId, orderNo, amount, refundType, reason, proofImages);

            OrderInfo order = orderInfoMapper.selectByOrderNo(orderNo);
            if (order == null) {
                throw new BusinessException(400, "订单不存在");
            }

            // 权限检查
            if (!order.getUserId().equals(userId)) {
                throw new BusinessException(403, "无权限操作此订单");
            }

            // 状态检查：待发货、待收货、已完成、退款中的订单可以申请/修改退款
            if (order.getOrderStatus() != OrderStatus.WAIT_SHIP.getCode()
                    && order.getOrderStatus() != OrderStatus.WAIT_RECEIVE.getCode()
                    && order.getOrderStatus() != OrderStatus.COMPLETED.getCode()
                    && order.getOrderStatus() != OrderStatus.REFUNDING.getCode()) {
                throw new BusinessException(400, "订单状态不允许退款");
            }

            // 已完成订单校验售后期限
            if (order.getOrderStatus() == OrderStatus.COMPLETED.getCode()) {
                LocalDateTime receiveTime = order.getReceiveTime();
                if (receiveTime != null) {
                    int afterSaleDays = 7;
                    try {
                        String configValue = systemConfigService.getConfigValueByKey("order_after_sale_days");
                        if (configValue != null && !configValue.isEmpty()) {
                            afterSaleDays = Integer.parseInt(configValue);
                        }
                    } catch (Exception e) {
                        log.warn("读取售后期限配置失败，使用默认值7天", e);
                    }
                    if (afterSaleDays > 0 && receiveTime.plusDays(afterSaleDays).isBefore(LocalDateTime.now())) {
                        throw new BusinessException(400, "售后期限已过（确认收货后" + afterSaleDays + "天内可申请），请与商家联系");
                    }
                }
            }

            // 验证退款金额
            BigDecimal refundAmount = new BigDecimal(amount);
            if (refundAmount.compareTo(order.getTotalAmount()) > 0) {
                throw new BusinessException(400, "退款金额不能超过订单金额");
            }

            // 判断是新申请还是修改申请
            boolean isNewRefund = order.getOrderStatus() != OrderStatus.REFUNDING.getCode();

            // 更新订单状态和退款信息
            if (isNewRefund) {
                // 新申请退款：更新状态为退款中
                order.setOrderStatus(OrderStatus.REFUNDING.getCode());
                log.info("新申请退款，订单状态更新为：退款中");
            } else {
                // 修改退款申请：保持退款中状态
                log.info("修改退款申请，保持退款中状态");
            }

            order.setCancelReason(reason); // 使用cancelReason字段保存退款原因
            order.setUpdateTime(LocalDateTime.now());

            // 使用remark字段保存退款详细信息（JSON格式）
            try {
                cn.hutool.json.JSONObject refundInfo = new cn.hutool.json.JSONObject();
                refundInfo.set("reason", reason);
                refundInfo.set("amount", amount);
                refundInfo.set("type", refundType != null ? refundType : "仅退款");
                refundInfo.set("description", description != null ? description : "");
                refundInfo.set("proofImages", proofImages != null ? proofImages : "");

                // 如果是修改申请，保留原来的申请时间；如果是新申请，使用当前时间
                if (isNewRefund) {
                    refundInfo.set("time", LocalDateTime.now().format(FORMATTER));
                } else {
                    // 尝试从原remark中读取原始申请时间
                    try {
                        if (order.getRemark() != null && !order.getRemark().isEmpty()) {
                            cn.hutool.json.JSONObject oldRefundInfo = cn.hutool.json.JSONUtil.parseObj(order.getRemark());
                            String originalTime = oldRefundInfo.getStr("time");
                            if (originalTime != null) {
                                refundInfo.set("time", originalTime);
                            } else {
                                refundInfo.set("time", LocalDateTime.now().format(FORMATTER));
                            }
                        } else {
                            refundInfo.set("time", LocalDateTime.now().format(FORMATTER));
                        }
                    } catch (Exception e) {
                        refundInfo.set("time", LocalDateTime.now().format(FORMATTER));
                    }
                }

                order.setRemark(refundInfo.toString());

                log.info("退款详细信息: {}", refundInfo.toString());
            } catch (Exception e) {
                log.warn("保存退款信息到remark失败", e);
            }

            orderInfoMapper.updateById(order);

            // TODO: 调用支付接口进行退款

            log.info("用户{}{}，订单号:{}, 退款信息已保存",
                    userId, isNewRefund ? "成功申请退款" : "成功修改退款申请", orderNo);
            return true;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("申请退款失败", e);
            throw new BusinessException(500, "申请退款失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelRefund(Long userId, String orderNo) {
        try {
            log.info("用户{}撤销退款，订单号:{}", userId, orderNo);

            OrderInfo order = orderInfoMapper.selectByOrderNo(orderNo);
            if (order == null) {
                throw new BusinessException(400, "订单不存在");
            }

            // 权限检查：只有买家可以撤销退款
            if (!order.getUserId().equals(userId)) {
                throw new BusinessException(403, "无权限操作此订单");
            }

            // 状态检查：只有退款中的订单可以撤销
            if (order.getOrderStatus() != OrderStatus.REFUNDING.getCode()) {
                throw new BusinessException(400, "订单状态不允许撤销退款");
            }

            // 恢复订单到原来的状态（已完成）
            order.setOrderStatus(OrderStatus.COMPLETED.getCode());
            order.setUpdateTime(LocalDateTime.now());
            orderInfoMapper.updateById(order);

            log.info("用户{}成功撤销退款，订单号:{}", userId, orderNo);
            return true;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("撤销退款失败", e);
            throw new BusinessException(500, "撤销退款失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteOrder(Long userId, String orderNo) {
        try {
            log.info("用户{}删除订单{}", userId, orderNo);
            OrderInfo order = orderInfoMapper.selectByOrderNo(orderNo);
            if (order == null) {
                throw new BusinessException(400, "订单不存在");
            }
            if (!order.getUserId().equals(userId)) {
                throw new BusinessException(403, "无权限操作此订单");
            }
            Integer st = order.getOrderStatus();
            // 只有已完成(5)、已取消(6)、已退款(8)的订单可以删除
            if (st == null || !(st == OrderStatus.COMPLETED.getCode()
                    || st == OrderStatus.CANCELED.getCode()
                    || st == OrderStatus.REFUNDED.getCode())) {
                throw new BusinessException(400, "仅已完成/已取消/已退款订单可删除");
            }
            // 逻辑删除：标记订单（order_item 表无 deleted 字段，主订单删除后订单项也不会被访问）
            com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<OrderInfo> ou =
                    new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<>();
            ou.set("deleted", 1).eq("order_no", orderNo).eq("user_id", userId);
            int rows = orderInfoMapper.update(new OrderInfo(), ou);

            log.info("用户{}逻辑删除订单{}完成，orderRows={}", userId, orderNo, rows);
            return rows > 0;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("删除订单失败", e);
            throw new BusinessException(500, "删除订单失败: " + e.getMessage());
        }
    }

    @Override
    public Result<JSONObject> verifyOrder(OrderCreateDTO dto) {
        JSONObject result = new JSONObject();
        result.set("variation", false);
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        User user = userMapper.selectById(userId);
        BigDecimal totalAmount = BigDecimal.ZERO;

        if (dto.getOrderType() != OrderType.PRODUCT.getCode()) {
            OrderCreateDTO.OrderItemDTO firstItem = CollectionUtil.getFirst(dto.getItems());
            if (firstItem != null) {
                totalAmount = new BigDecimal(firstItem.getPrice());
                if (dto.getOrderType() == OrderType.MEMBERSHIP.getCode()) {
                    if (user.getIsVip() != null && user.getIsVip() == 1) {
                        if (!NumberUtil.equals(user.getPackageId(), firstItem.getProductId())) {
                            AdminPackage userPackage = packageService.getById(user.getPackageId());
                            AdminPackage itemPackage = packageService.getById(firstItem.getProductId());
                            if (userPackage.getPrice().compareTo(itemPackage.getPrice()) < 0) {
                                BigDecimal divide = itemPackage.getPrice().divide(BigDecimal.valueOf(itemPackage.getValidDays()), 2, RoundingMode.HALF_UP);
                                ZonedDateTime zonedDateTime = user.getVipExpireTime().atZone(ZoneId.systemDefault());
                                long dayCount = DateUtil.between(Date.from(zonedDateTime.toInstant()), DateUtil.date(), DateUnit.DAY);
                                BigDecimal repairAmount = divide.divide(BigDecimal.valueOf(itemPackage.getValidDays()), 2, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(dayCount));
                            }
                        }
                    }
                }
            }
        } else {
            if (dto.getItems() == null || dto.getItems().isEmpty()) {
                return Result.error(400, "订单项不能为空");
            }

            com.example.ht.marketing.dto.MarketingQuote marketingGoodsQuote = isMarketingRequest(dto)
                    ? marketingQuoteService.quote(userId, dto, BigDecimal.ZERO) : null;
            Long sellerId = null;
            List<ShippingItem> shippingItems = new ArrayList<>();
            for (OrderCreateDTO.OrderItemDTO item : dto.getItems()) {
                if (item.getQuantity() == null || item.getQuantity() <= 0) {
                    return Result.error(400, "商品数量必须大于 0");
                }
                Product product = productMapper.selectById(item.getProductId());
                if (product == null || product.getStatus() == null || product.getStatus() != 1) {
                    return Result.error(400, "商品不存在或已下架");
                }
                if (sellerId == null) {
                    sellerId = product.getCreateUserId();
                } else if (!sellerId.equals(product.getCreateUserId())) {
                    return Result.error(400, "请分店铺分别下单");
                }
                if (product.getInventory() == null || product.getInventory() < item.getQuantity()) {
                    return Result.error(400, "商品库存不足");
                }

                BigDecimal expectedPrice = marketingGoodsQuote == null
                        ? productPriceService.resolvePurchasePrice(product, userId, item.getProductSpec())
                        : marketingGoodsQuote.getItems().get(shippingItems.size()).getUnitPrice();
                totalAmount = totalAmount.add(expectedPrice.multiply(BigDecimal.valueOf(item.getQuantity())));
                shippingItems.add(new ShippingItem(product, item, expectedPrice));
            }

            boolean isPickup = "pickup".equals(dto.getDeliveryType());
            if (isPickup) {
                requirePickupSupport(sellerId, shippingItems);
            }
            // 无收货地址时仍返回配送方式配置（自提入口可用）；运费按 0 展示，下单接口仍做最终校验。
            BigDecimal shippingFee = isPickup || dto.getAddressId() == null
                    ? BigDecimal.ZERO
                    : calculateShippingFee(userId, sellerId, shippingItems, dto.getAddressId());
            boolean identityRequired = requiresBuyerIdentity(sellerId, shippingItems);
            // 首次进入确认页时尚未填写实名信息，需要先把要求返回给前端；
            // 一旦客户端提交了任意实名字段，试算接口立即按同一规则复核格式。
            if (identityRequired && hasBuyerIdentityInput(dto)) {
                requireBuyerIdentity(dto);
            }
            Map<String, Object> deliveryOptions = resolveDeliveryOptions(sellerId, shippingItems);
            result.set("goodsTotalAmount", totalAmount.setScale(2, RoundingMode.HALF_UP));
            result.set("shippingFee", shippingFee);
            result.set("totalAmount", totalAmount.add(shippingFee).setScale(2, RoundingMode.HALF_UP));
            if (isMarketingRequest(dto)) {
                com.example.ht.marketing.dto.MarketingQuote quote = marketingQuoteService.quote(userId, dto, shippingFee);
                result.set("goodsTotalAmount", quote.getGoodsTotalAmount());
                result.set("totalAmount", quote.getTotalAmount());
                result.set("marketing", quote);
            }
            result.set("requireBuyerIdentity", identityRequired);
            result.set("orderTip", resolveSellerOrderTip(sellerId));
            result.set("deliveryOptions", deliveryOptions);
            result.set("expressOrderTip", deliveryOptions.getOrDefault("expressOrderTip", ""));
            result.set("pickupOrderTip", deliveryOptions.getOrDefault("pickupOrderTip", ""));
            result.set("pickupNeedContact", deliveryOptions.getOrDefault("pickupNeedContact", false));
            result.set("notDeliveryTip", deliveryOptions.getOrDefault("notDeliveryTip", ""));
            try {
                Map<String, Object> shippingRule = deliveryTemplateService.getShippingRule(sellerId);
                result.set("defaultDeliveryType", shippingRule.getOrDefault("defaultDeliveryType", "express"));
            } catch (Exception e) {
                result.set("defaultDeliveryType", "express");
            }
        }

        return Result.success(result);
    }

    private boolean isMarketingRequest(OrderCreateDTO dto) {
        return Integer.valueOf(OrderType.PRODUCT.getCode()).equals(dto.getOrderType())
                && (dto.getQuoteToken() != null || dto.getPromotionId() != null || dto.getUserCouponId() != null);
    }

    /**
     * 订单创建与订单确认共用的运费试算。模板未配置时保持旧订单兼容：按免运费处理。
     */
    private BigDecimal calculateShippingFee(Long userId,
                                            Long sellerId,
                                            List<ShippingItem> items,
                                            Long addressId) {
        UserAddress address = requireBuyerAddress(userId, addressId);
        if (sellerId == null || items == null || items.isEmpty()) {
            return BigDecimal.ZERO;
        }

        Map<Long, ShippingTemplateGroup> templateGroups = new java.util.LinkedHashMap<>();
        for (ShippingItem item : items) {
            DeliveryTemplate template = resolveProductDeliveryTemplate(sellerId, item.product);
            Long groupKey = template == null ? 0L : template.getId();
            ShippingTemplateGroup group = templateGroups.get(groupKey);
            if (group == null) {
                group = new ShippingTemplateGroup(template);
                templateGroups.put(groupKey, group);
            }
            group.items.add(item);
        }

        BigDecimal totalFee = BigDecimal.ZERO;
        BigDecimal highestFee = BigDecimal.ZERO;
        for (ShippingTemplateGroup group : templateGroups.values()) {
            BigDecimal groupGoodsAmount = group.items.stream()
                    .map(item -> (item.marketingUnitPrice != null ? item.marketingUnitPrice
                            : resolveExpectedPrice(item.product, item.item.getProductSpec()))
                            .multiply(BigDecimal.valueOf(item.item.getQuantity())))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal groupFee = calculateTemplateShippingFee(address, group.template, groupGoodsAmount, group.items);
            totalFee = totalFee.add(groupFee);
            if (groupFee.compareTo(highestFee) > 0) {
                highestFee = groupFee;
            }
        }

        Map<String, Object> shippingRule = deliveryTemplateService.getShippingRule(sellerId);
        boolean useHighestFee = shippingRule != null && "single".equals(String.valueOf(shippingRule.get("stackRule")));
        return (useHighestFee ? highestFee : totalFee).setScale(2, RoundingMode.HALF_UP);
    }

    private DeliveryTemplate resolveProductDeliveryTemplate(Long sellerId, Product product) {
        Long templateId = productDeliveryTemplateBindingRepository.findTemplateId(product.getId());
        if (templateId == null) {
            return deliveryTemplateService.getSellerDefaultTemplate(sellerId);
        }
        DeliveryTemplate template = deliveryTemplateService.getTemplateById(sellerId, templateId);
        if (template == null) {
            throw new BusinessException(400, "商品关联的运费模板不存在或无权使用");
        }
        return template;
    }

    /**
     * 同一订单任一商品的有效运费模板要求实名，即要求买家为整笔订单提供清关信息。
     */
    private boolean requiresBuyerIdentity(Long sellerId, List<ShippingItem> items) {
        if (sellerId == null || items == null || items.isEmpty()) {
            return false;
        }
        for (ShippingItem item : items) {
            DeliveryTemplate template = resolveProductDeliveryTemplate(sellerId, item.product);
            if (template != null && Integer.valueOf(1).equals(template.getRequireIdCard())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 旧版统一「下单提示」已废弃，改由发货设置中的快递/自提提示语承担。
     */
    private String resolveSellerOrderTip(Long sellerId) {
        return "";
    }

    /**
     * 聚合本单涉及模板的配送方式配置（快递/自提可用性、提示语、自提必填开关）。
     */
    private Map<String, Object> resolveDeliveryOptions(Long sellerId, List<ShippingItem> items) {
        java.util.Set<Long> seen = new java.util.HashSet<>();
        List<DeliveryTemplate> templates = new ArrayList<>();
        if (items != null) {
            for (ShippingItem item : items) {
                DeliveryTemplate t = resolveProductDeliveryTemplate(sellerId, item.product);
                if (t != null && seen.add(t.getId())) {
                    templates.add(t);
                }
            }
        }
        return deliveryTemplateService.getDeliveryOptions(templates);
    }

    /**
     * 自提下单前校验店铺至少有一个模板支持自提。
     */
    private void requirePickupSupport(Long sellerId, List<ShippingItem> items) {
        Map<String, Object> options = resolveDeliveryOptions(sellerId, items);
        if (!Boolean.TRUE.equals(options.get("pickupEnabled"))) {
            throw new BusinessException(400, "该店铺暂不支持自提");
        }
    }

    private boolean hasBuyerIdentityInput(OrderCreateDTO dto) {
        return StrUtil.isNotBlank(dto.getBuyerRealName()) || StrUtil.isNotBlank(dto.getBuyerIdCard());
    }

    /**
     * 服务端实名校验，不能依赖小程序前端校验结果。
     * 服务商由管理端 {@code /admin/order-identity-api} 配置，仅允许免费通道（默认 LOCAL）。
     */
    private BuyerIdentity requireBuyerIdentity(OrderCreateDTO dto) {
        String realName = StrUtil.trim(dto.getBuyerRealName());
        String idCard = StrUtil.trim(dto.getBuyerIdCard());
        if (StrUtil.isBlank(realName)) {
            throw new BusinessException(400, "该商品需要填写买家姓名");
        }
        if (realName.length() < 2 || realName.length() > 64) {
            throw new BusinessException(400, "买家姓名长度应为 2-64 个字符");
        }
        if (StrUtil.isBlank(idCard)) {
            throw new BusinessException(400, "该商品需要填写买家身份证号");
        }
        String normalizedIdCard = idCard.replaceAll("\\s+", "").toUpperCase(java.util.Locale.ROOT);

        com.example.ht.newdata.dto.OrderIdentityApiConfigVO identityApi =
                systemConfigService != null ? systemConfigService.getOrderIdentityApiConfig() : null;
        boolean verifyEnabled = identityApi == null || Boolean.TRUE.equals(identityApi.getEnabled());
        if (verifyEnabled) {
            // LOCAL：免费本地格式/校验位；未来若有其它免费服务商在此分支扩展
            if (!isValidChineseIdCard(normalizedIdCard)) {
                throw new BusinessException(400, "身份证号格式不正确");
            }
        }
        return new BuyerIdentity(realName, normalizedIdCard);
    }

    private boolean isValidChineseIdCard(String idCard) {
        if (idCard == null || !idCard.matches("^[1-9]\\d{5}(18|19|20)\\d{2}(0[1-9]|1[0-2])(0[1-9]|[12]\\d|3[01])\\d{3}[0-9X]$")) {
            return false;
        }
        try {
            LocalDate.parse(idCard.substring(6, 14), DateTimeFormatter.BASIC_ISO_DATE);
        } catch (Exception e) {
            return false;
        }
        int[] factors = {7, 9, 10, 5, 8, 4, 2, 1, 6, 3, 7, 9, 10, 5, 8, 4, 2};
        char[] parity = {'1', '0', 'X', '9', '8', '7', '6', '5', '4', '3', '2'};
        int sum = 0;
        for (int i = 0; i < 17; i++) {
            sum += (idCard.charAt(i) - '0') * factors[i];
        }
        return parity[sum % 11] == idCard.charAt(17);
    }

    private BigDecimal calculateTemplateShippingFee(UserAddress address,
                                                     DeliveryTemplate template,
                                                     BigDecimal goodsTotal,
                                                     List<ShippingItem> items) {
        if (template == null) {
            return BigDecimal.ZERO;
        }
        if (containsProvince(template.getNotDeliveryAreas(), address.getProvince())) {
            throw new BusinessException(400, "收货地区暂不支持配送");
        }

        List<ShippingArea> areas = shippingAreaService.getAreasByTemplateId(template.getId());
        if (areas == null || areas.isEmpty()) {
            return BigDecimal.ZERO;
        }
        ShippingArea rule = selectShippingArea(areas, address.getProvince());
        if (rule == null) {
            throw new BusinessException(400, "收货地区暂未配置运费规则");
        }

        int totalQuantity = items.stream().mapToInt(item -> item.item.getQuantity()).sum();
        if ("free".equals(rule.getType()) || isConditionFree(rule, goodsTotal, totalQuantity)) {
            return BigDecimal.ZERO;
        }

        BigDecimal shippingFee;
        switch (rule.getType()) {
            case "fixed":
                shippingFee = valueOrZero(rule.getFixedPrice());
                break;
            case "byQuantity":
                shippingFee = calculateByQuantity(rule, items);
                break;
            case "byWeight":
                shippingFee = calculateByWeight(rule, items);
                break;
            default:
                throw new BusinessException(400, "运费模板规则类型无效");
        }
        return shippingFee.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

    private UserAddress requireBuyerAddress(Long userId, Long addressId) {
        UserAddress address = addressId == null ? null : userAddressMapper.selectById(addressId);
        if (address == null || address.getUserId() == null || !address.getUserId().equals(userId)) {
            throw new BusinessException(400, "收货地址不存在或无权使用");
        }
        return address;
    }

    private ShippingArea selectShippingArea(List<ShippingArea> areas, String province) {
        ShippingArea defaultArea = null;
        for (ShippingArea area : areas) {
            if (StrUtil.isBlank(area.getProvinces()) || "[]".equals(area.getProvinces().trim())) {
                if (defaultArea == null) {
                    defaultArea = area;
                }
                continue;
            }
            if (containsProvince(area.getProvinces(), province)) {
                return area;
            }
        }
        return defaultArea;
    }

    private boolean containsProvince(String provinces, String province) {
        if (StrUtil.isBlank(provinces) || StrUtil.isBlank(province)) {
            return false;
        }
        try {
            List<?> values = JSON.readValue(provinces, List.class);
            return values.stream().anyMatch(value -> province.equals(String.valueOf(value)));
        } catch (Exception ignored) {
            // 兼容早期可能保存的逗号分隔字符串。
            return Arrays.stream(provinces.split(","))
                    .map(value -> value.replace("\"", "").trim())
                    .anyMatch(province::equals);
        }
    }

    private boolean isConditionFree(ShippingArea rule, BigDecimal goodsTotal, int totalQuantity) {
        boolean byAmount = Boolean.TRUE.equals(rule.getConditionFree())
                && rule.getFreeThreshold() != null
                && rule.getFreeThreshold().compareTo(BigDecimal.ZERO) > 0
                && goodsTotal.compareTo(rule.getFreeThreshold()) >= 0;
        boolean byQuantity = Boolean.TRUE.equals(rule.getConditionFree())
                && rule.getFreeQuantity() != null
                && rule.getFreeQuantity() > 0
                && totalQuantity >= rule.getFreeQuantity();
        return byAmount || byQuantity;
    }

    private BigDecimal calculateByQuantity(ShippingArea rule, List<ShippingItem> items) {
        int maxQuantity = rule.getMaxQuantity() == null ? 0 : rule.getMaxQuantity();
        if (maxQuantity <= 0) {
            throw new BusinessException(400, "按件数运费规则未设置首件数");
        }
        int quantity = items.stream().mapToInt(item -> item.item.getQuantity()).sum();
        BigDecimal fee = valueOrZero(rule.getBaseFee());
        if (quantity <= maxQuantity || rule.getAddQuantity() == null || rule.getAddQuantity() <= 0) {
            return fee;
        }
        int extraTimes = (int) Math.ceil((quantity - maxQuantity) / (double) rule.getAddQuantity());
        return fee.add(valueOrZero(rule.getAddFee()).multiply(BigDecimal.valueOf(extraTimes)));
    }

    private BigDecimal calculateByWeight(ShippingArea rule, List<ShippingItem> items) {
        BigDecimal maxWeight = rule.getMaxWeight();
        if (maxWeight == null || maxWeight.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(400, "按重量运费规则未设置首重");
        }
        BigDecimal totalWeight = BigDecimal.ZERO;
        for (ShippingItem item : items) {
            BigDecimal unitWeight = resolveItemWeight(item.product, item.item.getProductSpec());
            if (unitWeight == null || unitWeight.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException(400, "商品“" + item.product.getName() + "”未设置重量，无法按重量计算运费");
            }
            totalWeight = totalWeight.add(unitWeight.multiply(BigDecimal.valueOf(item.item.getQuantity())));
        }
        BigDecimal fee = valueOrZero(rule.getBaseFee());
        if (totalWeight.compareTo(maxWeight) <= 0 || rule.getAddWeight() == null || rule.getAddWeight().compareTo(BigDecimal.ZERO) <= 0) {
            return fee;
        }
        BigDecimal extraWeight = totalWeight.subtract(maxWeight);
        BigDecimal extraTimes = extraWeight.divide(rule.getAddWeight(), 0, RoundingMode.CEILING);
        return fee.add(valueOrZero(rule.getAddFee()).multiply(extraTimes));
    }

    private BigDecimal resolveItemWeight(Product product, String productSpec) {
        if (StrUtil.isNotBlank(productSpec)) {
            String[] specParts = productSpec.split(" / ");
            if (specParts.length >= 2) {
                ProductSpec spec = productSpecMapper.selectByProductIdAndSpecValues(
                        product.getId(), specParts[0].trim(), specParts[1].trim());
                if (spec != null && spec.getWeight() != null) {
                    return spec.getWeight();
                }
            }
        }
        return product.getWeight();
    }

    private BigDecimal resolveExpectedPrice(Product product, String productSpec) {
        BigDecimal expectedPrice = product.getPriceNum();
        if (StrUtil.isBlank(productSpec) || StrUtil.isBlank(product.getSpecDetailList())) {
            return expectedPrice;
        }
        try {
            List<Map> specDetailList = JSONUtil.parseArray(product.getSpecDetailList()).toList(Map.class);
            String[] specParts = productSpec.split(" / ");
            if (specParts.length >= 2) {
                String color = specParts[0].trim();
                String size = specParts[1].trim();
                for (Map specDetail : specDetailList) {
                    if (color.equals(specDetail.get("specValue")) && size.equals(specDetail.get("subSpecValue"))) {
                        Object priceObj = specDetail.get("price");
                        if (priceObj != null) {
                            return new BigDecimal(priceObj.toString());
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("解析规格价格失败，使用默认价格: {}", e.getMessage());
        }
        return expectedPrice;
    }

    private BigDecimal valueOrZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static class ShippingItem {
        private final Product product;
        private final OrderCreateDTO.OrderItemDTO item;

        private final BigDecimal marketingUnitPrice;

        private ShippingItem(Product product, OrderCreateDTO.OrderItemDTO item, BigDecimal marketingUnitPrice) {
            this.product = product;
            this.item = item;
            this.marketingUnitPrice = marketingUnitPrice;
        }
    }

    private static class ShippingTemplateGroup {
        private final DeliveryTemplate template;
        private final List<ShippingItem> items = new ArrayList<>();

        private ShippingTemplateGroup(DeliveryTemplate template) {
            this.template = template;
        }
    }

    private static class BuyerIdentity {
        private final String realName;
        private final String idCard;

        private BuyerIdentity(String realName, String idCard) {
            this.realName = realName;
            this.idCard = idCard;
        }
    }

    /**
     * 列表专用：使用预查询数据转换OrderInfo为OrderDetailDTO，避免N+1查询
     */
    private OrderDetailDTO convertToListDTO(OrderInfo order,
                                            List<OrderItem> orderItems,
                                            RefundOrder refundOrder,
                                            Map<Long, User> userMap,
                                            Map<Long, Product> productFixMap) {
        OrderDetailDTO dto = new OrderDetailDTO();

        // 基础信息
        dto.setId(order.getId());
        dto.setOrderNo(order.getOrderNo());
        dto.setUserId(order.getUserId());
        dto.setSellerId(order.getSellerId());
        dto.setOrderStatus(order.getOrderStatus());
        dto.setTotalAmount(order.getTotalAmount());
        dto.setShippingFee(order.getShippingFee());
        dto.setReceiverInfo(order.getReceiverInfo());
        fillBuyerIdentityDTO(order, dto);
        dto.setAddressId(order.getAddressId());
        dto.setDeliveryType(order.getDeliveryType());
        dto.setPickupPointId(order.getPickupPointId());
        dto.setPickupPointName(order.getPickupPointName());
        fillPickupSnapshotDTO(order, dto);
        dto.setPickupContactName(order.getPickupContactName());
        dto.setPickupContactPhone(order.getPickupContactPhone());
        dto.setRemark(order.getRemark());
        dto.setOrderType(order.getOrderType());
        dto.setPayMethod(order.getPayMethod());
        dto.setTransactionId(order.getTransactionId());

        // 用户名信息（从预查询 Map 中取）
        try {
            User buyer = order.getUserId() != null ? userMap.get(order.getUserId()) : null;
            if (buyer != null) {
                dto.setUserName(buyer.getNickname() != null ? buyer.getNickname() : buyer.getUsername());
                dto.setUserAvatar(buyer.getAvatarName());
            }
            User seller = order.getSellerId() != null ? userMap.get(order.getSellerId()) : null;
            if (seller != null) {
                dto.setSellerName(seller.getNickname() != null ? seller.getNickname() : seller.getUsername());
                dto.setSellerAvatar(seller.getAvatarName());
            }
        } catch (Exception e) {
            log.warn("填充用户名信息失败", e);
        }

        // 时间信息
        dto.setCreateTime(order.getCreateTime() != null ? order.getCreateTime().format(FORMATTER) : null);
        dto.setUpdateTime(order.getUpdateTime() != null ? order.getUpdateTime().format(FORMATTER) : null);
        dto.setPayTime(order.getPayTime() != null ? order.getPayTime().format(FORMATTER) : null);
        dto.setShipTime(order.getShipTime() != null ? order.getShipTime().format(FORMATTER) : null);
        dto.setReceiveTime(order.getReceiveTime() != null ? order.getReceiveTime().format(FORMATTER) : null);
        dto.setCancelTime(order.getCancelTime() != null ? order.getCancelTime().format(FORMATTER) : null);
        dto.setCancelReason(order.getCancelReason());

        // 物流信息
        dto.setLogisticsCompany(order.getLogisticsCompany());
        dto.setTrackingNo(order.getTrackingNo());

        // 订单项（从预查询数据中取）
        if (orderItems != null && !orderItems.isEmpty()) {
            List<OrderDetailDTO.OrderItemDTO> itemDTOs = orderItems.stream().map(item -> {
                OrderDetailDTO.OrderItemDTO itemDTO = new OrderDetailDTO.OrderItemDTO();
                itemDTO.setId(item.getId());
                itemDTO.setProductId(item.getProductId());
                itemDTO.setProductName(item.getProductName());
                itemDTO.setProductImage(item.getProductImage());
                itemDTO.setProductSpec(item.getProductSpec());
                itemDTO.setQuantity(item.getQuantity());
                itemDTO.setUnitPrice(item.getUnitPrice());
                itemDTO.setTotalAmount(item.getTotalAmount());
                itemDTO.setProductDesc(item.getProductDesc());
                itemDTO.setOriginalPrice(item.getOriginalPrice());
                itemDTO.setSellerId(item.getSellerId());
                itemDTO.setSellerNickname(item.getSellerNickname());
                itemDTO.setSellerAvatar(item.getSellerAvatar());

                // 补全空的商品名称和图片（从预查询 Map 中取）
                Product fixProduct = item.getProductId() != null ? productFixMap.get(item.getProductId()) : null;
                if (fixProduct != null) {
                    if (StrUtil.isBlank(itemDTO.getProductName())) {
                        String name = fixProduct.getName();
                        if (StrUtil.isNotBlank(name)) {
                            itemDTO.setProductName(name);
                        } else if (StrUtil.isNotBlank(fixProduct.getDescription())) {
                            itemDTO.setProductName(fixProduct.getDescription());
                        }
                    }
                    if (StrUtil.isBlank(itemDTO.getProductImage()) || "[]".equals(itemDTO.getProductImage())) {
                        String imageList = fixProduct.getImageList();
                        if (StrUtil.isNotBlank(imageList) && !"[]".equals(imageList.trim())) {
                            itemDTO.setProductImage(imageList);
                        } else if (StrUtil.isNotBlank(fixProduct.getMainImage())) {
                            itemDTO.setProductImage("[\"" + fixProduct.getMainImage() + "\"]");
                        }
                    }
                }

                return itemDTO;
            }).collect(Collectors.toList());
            dto.setItems(itemDTOs);
        } else {
            // 没有订单项，使用主表数据构建
            OrderDetailDTO.OrderItemDTO itemDTO = new OrderDetailDTO.OrderItemDTO();
            itemDTO.setProductId(order.getProductId());
            itemDTO.setProductName(order.getProductName());
            itemDTO.setProductImage(order.getProductImage());
            itemDTO.setProductSpec(order.getProductSpec());
            itemDTO.setQuantity(order.getQuantity());
            itemDTO.setUnitPrice(order.getUnitPrice());
            itemDTO.setTotalAmount(order.getTotalAmount());
            dto.setItems(java.util.Collections.singletonList(itemDTO));
        }

        // 退款单信息（从预查询数据中取）
        if (refundOrder != null) {
            dto.setRefundNo(refundOrder.getRefundNo());
            dto.setRefundStatus(refundOrder.getRefundStatus());
            dto.setRefundStatusDesc(getRefundStatusDesc(refundOrder.getRefundStatus()));
            dto.setRefundAmount(refundOrder.getRefundAmount());
            dto.setRefundReason(refundOrder.getRefundReason());
            dto.setRefundDescription(refundOrder.getDescription());
            dto.setRefundType(refundOrder.getRefundType());
            dto.setSellerResponse(refundOrder.getSellerResponse());
            if (refundOrder.getCreateTime() != null) {
                dto.setRefundApplyTime(refundOrder.getCreateTime().format(FORMATTER));
            }
            if (refundOrder.getRefundTime() != null) {
                dto.setRefundTime(refundOrder.getRefundTime().format(FORMATTER));
            }
            if (refundOrder.getRefundType() != null && refundOrder.getRefundType() == 2) {
                dto.setReturnExpressCompany(refundOrder.getReturnExpressCompany());
                dto.setReturnExpressNo(refundOrder.getReturnExpressNo());
                if (refundOrder.getReturnShipTime() != null) {
                    dto.setReturnShipTime(refundOrder.getReturnShipTime().format(FORMATTER));
                }
            }
        }

        return dto;
    }

    /**
     * 将OrderInfo转换为OrderDetailDTO
     * @param order 订单实体
     * @return 订单详情DTO
     */
    private OrderDetailDTO convertToDetailDTO(OrderInfo order) {
        OrderDetailDTO dto = new OrderDetailDTO();

        // 基础信息
        dto.setId(order.getId());
        dto.setOrderNo(order.getOrderNo());
        dto.setUserId(order.getUserId());
        dto.setSellerId(order.getSellerId());
        dto.setOrderStatus(order.getOrderStatus());
        dto.setTotalAmount(order.getTotalAmount());
        dto.setShippingFee(order.getShippingFee());
        dto.setReceiverInfo(order.getReceiverInfo());
        fillBuyerIdentityDTO(order, dto);
        dto.setAddressId(order.getAddressId());
        dto.setDeliveryType(order.getDeliveryType());
        dto.setPickupPointId(order.getPickupPointId());
        dto.setPickupPointName(order.getPickupPointName());
        fillPickupSnapshotDTO(order, dto);
        dto.setPickupContactName(order.getPickupContactName());
        dto.setPickupContactPhone(order.getPickupContactPhone());
        dto.setRemark(order.getRemark());
        dto.setOrderType(order.getOrderType());

        // 支付方式
        dto.setPayMethod(order.getPayMethod());

        // 微信交易号：优先从order_info获取，为空则从payment_order表补充
        String transactionId = order.getTransactionId();
        if (StrUtil.isBlank(transactionId) && StrUtil.isNotBlank(order.getPayOrderNo())) {
            try {
                PaymentOrder paymentOrder = paymentOrderMapper.selectByPayOrderNo(order.getPayOrderNo());
                if (paymentOrder != null) {
                    // 优先使用渠道交易号（微信原始交易号），其次使用汇付流水号
                    transactionId = StrUtil.isNotBlank(paymentOrder.getChannelTradeNo())
                            ? paymentOrder.getChannelTradeNo()
                            : paymentOrder.getThirdPayNo();
                }
            } catch (Exception e) {
                log.warn("查询支付订单获取交易号失败: {}", e.getMessage());
            }
        }
        dto.setTransactionId(transactionId);

        // 填充用户名信息
        try {
            if (order.getUserId() != null) {
                User buyer = userMapper.selectById(order.getUserId());
                if (buyer != null) {
                    dto.setUserName(buyer.getNickname() != null ? buyer.getNickname() : buyer.getUsername());
                    dto.setUserAvatar(buyer.getAvatarName());
                }
            }
            if (order.getSellerId() != null) {
                User seller = userMapper.selectById(order.getSellerId());
                if (seller != null) {
                    dto.setSellerName(seller.getNickname() != null ? seller.getNickname() : seller.getUsername());
                    dto.setSellerAvatar(seller.getAvatarName());
                }
            }
        } catch (Exception e) {
            log.warn("填充用户名信息失败", e);
        }

        // 时间信息
        dto.setCreateTime(order.getCreateTime() != null ? order.getCreateTime().format(FORMATTER) : null);
        dto.setUpdateTime(order.getUpdateTime() != null ? order.getUpdateTime().format(FORMATTER) : null);
        dto.setPayTime(order.getPayTime() != null ? order.getPayTime().format(FORMATTER) : null);
        dto.setShipTime(order.getShipTime() != null ? order.getShipTime().format(FORMATTER) : null);
        dto.setReceiveTime(order.getReceiveTime() != null ? order.getReceiveTime().format(FORMATTER) : null);
        dto.setCancelTime(order.getCancelTime() != null ? order.getCancelTime().format(FORMATTER) : null);
        dto.setCancelReason(order.getCancelReason());

        // 物流信息
        dto.setLogisticsCompany(order.getLogisticsCompany());
        dto.setTrackingNo(order.getTrackingNo());

        // 查询订单项
        List<OrderItem> orderItems = orderItemMapper.selectByOrderNo(order.getOrderNo());
        if (orderItems != null && !orderItems.isEmpty()) {
            // 收集需要补全图片/名称的商品ID
            List<Long> needFixProductIds = orderItems.stream()
                    .filter(it -> it.getProductId() != null &&
                            (StrUtil.isBlank(it.getProductName()) ||
                             StrUtil.isBlank(it.getProductImage()) || "[]".equals(it.getProductImage())))
                    .map(OrderItem::getProductId)
                    .distinct()
                    .collect(Collectors.toList());

            Map<Long, Product> productFixMap = java.util.Collections.emptyMap();
            if (!needFixProductIds.isEmpty()) {
                productFixMap = productMapper.selectBatchIds(needFixProductIds).stream()
                        .collect(Collectors.toMap(Product::getId, p -> p));
            }

            final Map<Long, Product> fixMap = productFixMap;
            List<OrderDetailDTO.OrderItemDTO> itemDTOs = orderItems.stream().map(item -> {
                OrderDetailDTO.OrderItemDTO itemDTO = new OrderDetailDTO.OrderItemDTO();
                itemDTO.setId(item.getId());
                itemDTO.setProductId(item.getProductId());
                itemDTO.setProductName(item.getProductName());
                itemDTO.setProductImage(item.getProductImage());
                itemDTO.setProductSpec(item.getProductSpec());
                itemDTO.setQuantity(item.getQuantity());
                itemDTO.setUnitPrice(item.getUnitPrice());
                itemDTO.setTotalAmount(item.getTotalAmount());
                // 交易快照字段
                itemDTO.setProductDesc(item.getProductDesc());
                itemDTO.setOriginalPrice(item.getOriginalPrice());
                itemDTO.setSellerId(item.getSellerId());
                itemDTO.setSellerNickname(item.getSellerNickname());
                itemDTO.setSellerAvatar(item.getSellerAvatar());

                // 补全空的商品名称和图片
                Product fixProduct = item.getProductId() != null ? fixMap.get(item.getProductId()) : null;
                if (fixProduct != null) {
                    // 补全名称
                    if (StrUtil.isBlank(itemDTO.getProductName())) {
                        String name = fixProduct.getName();
                        if (StrUtil.isNotBlank(name)) {
                            itemDTO.setProductName(name);
                        } else if (StrUtil.isNotBlank(fixProduct.getDescription())) {
                            itemDTO.setProductName(fixProduct.getDescription());
                        }
                    }
                    // 补全图片
                    if (StrUtil.isBlank(itemDTO.getProductImage()) || "[]".equals(itemDTO.getProductImage())) {
                        String imageList = fixProduct.getImageList();
                        if (StrUtil.isNotBlank(imageList) && !"[]".equals(imageList.trim())) {
                            itemDTO.setProductImage(imageList);
                        } else if (StrUtil.isNotBlank(fixProduct.getMainImage())) {
                            itemDTO.setProductImage("[\"" + fixProduct.getMainImage() + "\"]");
                        } else if (sysDocService != null) {
                            try {
                                String docIdsStr = fixProduct.getImageDocIds();
                                if (StrUtil.isNotBlank(docIdsStr) && !"[]".equals(docIdsStr.trim())) {
                                    java.util.List<Long> docIds = JSONUtil.toList(
                                            JSONUtil.parseArray(docIdsStr), Long.class);
                                    if (!docIds.isEmpty()) {
                                        Map<Long, String> urlMap = sysDocService.resolveAccessUrlByIds(docIds);
                                        java.util.List<String> urls = new java.util.ArrayList<>();
                                        for (Long docId : docIds) {
                                            String url = urlMap.get(docId);
                                            if (StrUtil.isNotBlank(url)) urls.add(url);
                                        }
                                        if (!urls.isEmpty()) {
                                            itemDTO.setProductImage(JSONUtil.toJsonStr(urls));
                                        }
                                    }
                                }
                            } catch (Exception e) {
                                log.warn("订单查询补全商品图片失败, productId: {}", fixProduct.getId(), e);
                            }
                        }
                    }
                    // 清理规格中的null值
                    String spec = itemDTO.getProductSpec();
                    if (spec != null && spec.contains("null")) {
                        StringBuilder cleanSpec = new StringBuilder();
                        for (String part : spec.split("\\|")) {
                            if (part != null && !part.contains("null")) {
                                if (cleanSpec.length() > 0) cleanSpec.append("|");
                                cleanSpec.append(part);
                            }
                        }
                        itemDTO.setProductSpec(cleanSpec.length() > 0 ? cleanSpec.toString() : "");
                    }
                }

                return itemDTO;
            }).collect(Collectors.toList());
            dto.setItems(itemDTOs);
        } else {
            // 如果没有订单项，使用主表数据构建一个
            OrderDetailDTO.OrderItemDTO itemDTO = new OrderDetailDTO.OrderItemDTO();
            itemDTO.setProductId(order.getProductId());
            itemDTO.setProductName(order.getProductName());
            itemDTO.setProductImage(order.getProductImage());
            itemDTO.setProductSpec(order.getProductSpec());
            itemDTO.setQuantity(order.getQuantity());
            itemDTO.setUnitPrice(order.getUnitPrice());
            itemDTO.setTotalAmount(order.getTotalAmount());
            dto.setItems(java.util.Collections.singletonList(itemDTO));
        }

        // 查询退款单信息
        try {
            RefundOrder refundOrder = refundOrderMapper.selectByBizOrderNo(order.getOrderNo());
            if (refundOrder != null) {
                dto.setRefundNo(refundOrder.getRefundNo());
                dto.setRefundStatus(refundOrder.getRefundStatus());
                dto.setRefundStatusDesc(getRefundStatusDesc(refundOrder.getRefundStatus()));
                dto.setRefundAmount(refundOrder.getRefundAmount());
                dto.setRefundReason(refundOrder.getRefundReason());
                dto.setRefundDescription(refundOrder.getDescription());
                dto.setRefundType(refundOrder.getRefundType());
                dto.setSellerResponse(refundOrder.getSellerResponse());
                if (refundOrder.getCreateTime() != null) {
                    dto.setRefundApplyTime(refundOrder.getCreateTime().format(FORMATTER));
                }
                if (refundOrder.getRefundTime() != null) {
                    dto.setRefundTime(refundOrder.getRefundTime().format(FORMATTER));
                }

                // 退货退款类型时，填充退货物流信息
                if (refundOrder.getRefundType() != null && refundOrder.getRefundType() == 2) {
                    dto.setReturnExpressCompany(refundOrder.getReturnExpressCompany());
                    dto.setReturnExpressNo(refundOrder.getReturnExpressNo());
                    if (refundOrder.getReturnShipTime() != null) {
                        dto.setReturnShipTime(refundOrder.getReturnShipTime().format(FORMATTER));
                    }
                }

                // 退货退款类型时，查询卖家退货地址
                if (refundOrder.getRefundType() != null && refundOrder.getRefundType() == 2) {
                    try {
                        QueryWrapper<UserAddress> addrWrapper = new QueryWrapper<>();
                        addrWrapper.eq("user_id", order.getSellerId())
                                   .eq("is_default", 1)
                                   .eq("deleted", 0)
                                   .last("limit 1");
                        UserAddress sellerAddr = userAddressMapper.selectOne(addrWrapper);
                        if (sellerAddr == null) {
                            addrWrapper = new QueryWrapper<>();
                            addrWrapper.eq("user_id", order.getSellerId())
                                       .eq("deleted", 0)
                                       .orderByDesc("update_time")
                                       .last("limit 1");
                            sellerAddr = userAddressMapper.selectOne(addrWrapper);
                        }
                        if (sellerAddr != null) {
                            JSONObject addrJson = new JSONObject();
                            addrJson.set("name", sellerAddr.getName());
                            addrJson.set("phone", sellerAddr.getPhone());
                            addrJson.set("province", sellerAddr.getProvince());
                            addrJson.set("city", sellerAddr.getCity());
                            addrJson.set("area", sellerAddr.getArea());
                            addrJson.set("address", sellerAddr.getAddress());
                            dto.setSellerReturnAddress(addrJson.toString());
                        }
                    } catch (Exception e) {
                        log.warn("查询卖家退货地址失败 orderNo={}", order.getOrderNo(), e);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("查询退款单信息失败 orderNo={}", order.getOrderNo(), e);
        }

        // 注入系统配置（供前端倒计时使用）
        try {
            String autoConfirmDays = systemConfigService.getConfigValueByKey("order_auto_confirm_days");
            String refundAutoApproveHours = systemConfigService.getConfigValueByKey("order_refund_auto_approve_hours");
            String afterSaleDays = systemConfigService.getConfigValueByKey("order_after_sale_days");
            if (StrUtil.isNotBlank(autoConfirmDays)) {
                dto.setAutoConfirmDays(Integer.parseInt(autoConfirmDays));
            }
            if (StrUtil.isNotBlank(refundAutoApproveHours)) {
                dto.setRefundAutoApproveHours(Integer.parseInt(refundAutoApproveHours));
            }
            if (StrUtil.isNotBlank(afterSaleDays)) {
                dto.setAfterSaleDays(Integer.parseInt(afterSaleDays));
            }
        } catch (Exception e) {
            log.warn("注入订单配置失败", e);
        }

        return dto;
    }

    private void fillBuyerIdentityDTO(OrderInfo order, OrderDetailDTO dto) {
        boolean identityRequired = Integer.valueOf(1).equals(order.getIdentityRequired());
        dto.setIdentityRequired(identityRequired);
        if (!identityRequired) {
            return;
        }
        dto.setBuyerRealName(order.getBuyerRealName());
        String idCard = orderIdentityCryptoService.decrypt(order.getBuyerIdCardCiphertext());
        dto.setBuyerIdCardMasked(maskIdCard(idCard));
    }

    private void fillPickupSnapshotDTO(OrderInfo order, OrderDetailDTO dto) {
        dto.setPickupPointAddress(order.getPickupPointAddress());
        dto.setPickupPointPhone(order.getPickupPointPhone());
        dto.setPickupWarehouseName(order.getPickupWarehouseName());
        dto.setPickupVerifyCode(order.getPickupVerifyCode());
        dto.setPickupVerified(Integer.valueOf(1).equals(order.getPickupVerified()));
        dto.setPickupVerifyTime(order.getPickupVerifyTime() != null
                ? order.getPickupVerifyTime().format(FORMATTER) : null);
        dto.setPickupLatitude(order.getPickupLatitude());
        dto.setPickupLongitude(order.getPickupLongitude());
    }

    /**
     * 卖家核销自提订单
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean verifyPickup(Long sellerId, String orderNo, String verifyCode) {
        OrderInfo order = orderInfoMapper.selectByOrderNo(orderNo);
        if (order == null) {
            throw new BusinessException(404, "订单不存在");
        }
        if (!sellerId.equals(order.getSellerId())) {
            throw new BusinessException(403, "无权核销此订单");
        }
        if (!"pickup".equals(order.getDeliveryType())) {
            throw new BusinessException(400, "非自提订单不能核销");
        }
        if (Integer.valueOf(1).equals(order.getPickupVerified())) {
            throw new BusinessException(400, "该订单已核销");
        }
        if (order.getOrderStatus() == null
                || (order.getOrderStatus() != OrderStatus.PENDING_SHIPMENT.getCode()
                && order.getOrderStatus() != OrderStatus.WAIT_SHIP.getCode())) {
            throw new BusinessException(400, "当前订单状态不可核销");
        }
        if (StrUtil.isBlank(verifyCode) || !verifyCode.trim().equalsIgnoreCase(StrUtil.nullToEmpty(order.getPickupVerifyCode()))) {
            throw new BusinessException(400, "核销码不正确");
        }
        order.setPickupVerified(1);
        order.setPickupVerifyTime(LocalDateTime.now());
        order.setOrderStatus(OrderStatus.COMPLETED.getCode());
        order.setReceiveTime(LocalDateTime.now());
        order.setUpdateTime(LocalDateTime.now());
        orderInfoMapper.updateById(order);

        if (commissionService != null) {
            try {
                commissionService.calculateOrderCommission(orderNo, order.getUserId(), order.getTotalAmount());
            } catch (Exception e) {
                log.warn("自提核销后计算佣金失败 orderNo={}", orderNo, e);
            }
        }
        log.info("自提核销成功 orderNo={}, sellerId={}", orderNo, sellerId);
        return true;
    }

    private String maskIdCard(String idCard) {
        if (StrUtil.isBlank(idCard)) {
            return "";
        }
        if (idCard.length() <= 8) {
            return "********";
        }
        return idCard.substring(0, 6) + "********" + idCard.substring(idCard.length() - 4);
    }

    /**
     * 获取退款状态描述
     */
    private String getRefundStatusDesc(Integer status) {
        if (status == null) return "未知";
        switch (status) {
            case 1: return "申请中";
            case 2: return "退款中";
            case 3: return "退款成功";
            case 4: return "退款失败";
            case 5: return "已关闭";
            case 6: return "卖家已拒绝";
            case 7: return "平台介入中";
            default: return "未知";
        }
    }
}
