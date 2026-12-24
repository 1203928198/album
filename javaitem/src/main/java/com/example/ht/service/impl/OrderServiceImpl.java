package com.example.ht.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.DateUnit;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;

import java.util.Map;
import java.util.Arrays;
import java.util.Set;
import java.util.HashSet;
import java.util.List;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Collections;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.commission.service.CommissionService;
import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.dto.OrderCreateDTO;
import com.example.ht.dto.OrderCreateResponseDTO;
import com.example.ht.dto.OrderDetailDTO;
import com.example.ht.dto.OrderListQueryDTO;
import com.example.ht.dto.OrderRefundDTO;
import com.example.ht.dto.SaveShipInfoDTO;
import com.example.ht.dto.ShipPackagesDTO;
import com.example.ht.dto.TraceWaybillDTO;
import com.example.ht.dto.UpdateLogisticsDTO;
import com.example.ht.entity.OrderInfo;
import com.example.ht.entity.OrderItem;
import com.example.ht.entity.OrderPackage;
import com.example.ht.entity.OrderPackageItem;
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
import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ProductSpec;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.shopstat.event.ShopStatProductChangedEvent;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.service.OrderService;
import com.example.ht.service.WalletService;
import com.example.ht.service.WxLogisticsService;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.doc.entity.SysDoc;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.product.service.ProductService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.stream.Collectors;

/**
 * 订单Service实现类
 *
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    // 注入CommissionService（使用@Autowired避免循环依赖）
    @Autowired(required = false)
    @Lazy
    private CommissionService commissionService;

    @Autowired(required = false)
    private com.example.ht.push.service.PushNotificationService pushNotificationService;

    @Autowired(required = false)
    private WalletService walletService;

    @Autowired(required = false)
    private WxLogisticsService wxLogisticsService;

    @Autowired
    private ProductService productService;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired(required = false)
    private SysDocService sysDocService;

    @Autowired
    private com.example.ht.newdata.service.SystemConfigService systemConfigService;

    private final OrderInfoMapper orderInfoMapper;
    private final ProductMapper productMapper;
    private final UserMapper userMapper;
    private final OrderItemMapper orderItemMapper;
    private final UserAddressMapper userAddressMapper;
    private static final com.fasterxml.jackson.databind.ObjectMapper JSON = new com.fasterxml.jackson.databind.ObjectMapper();
    private final OrderPackageMapper orderPackageMapper;
    private final OrderPackageItemMapper orderPackageItemMapper;
    private final com.example.ht.product.mapper.ProductSpecMapper productSpecMapper;

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final AdminPackageService packageService;
    private final AdminPackageCardService packageCardService;
    private final PaymentOrderMapper paymentOrderMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderCreateResponseDTO createOrder(Long userId, OrderCreateDTO dto) {
        try {
            log.info("用户{}创建订单，订单项数量:{}", userId, dto.getItems().size());

            // 验证订单项数量
            if (dto.getItems().isEmpty()) {
                throw new BusinessException(400, "订单项不能为空");
            }

            // 支持多商品：遍历校验、同卖家校验、汇总金额
            BigDecimal totalAmount = BigDecimal.ZERO;
            Long sellerId = null;
            String firstProductName = null;
            String firstProductImage = null;
            Long firstProductId = null;
            String firstProductSpec = null;

            if (dto.getOrderType() == OrderType.PRODUCT.getCode()) {
                for (OrderCreateDTO.OrderItemDTO item : dto.getItems()) {
                    // 1. 验证商品信息（通过service获取，确保图片URL已解析）
                    Product product = productService.getProductById(item.getProductId());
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
                    BigDecimal expectedPrice = product.getPriceNum();

                    // 如果有规格信息，需要从规格详情中获取实际价格
                    if (StrUtil.isNotBlank(item.getProductSpec()) && StrUtil.isNotBlank(product.getSpecDetailList())) {
                        try {
                            // 解析规格详情列表
                            List<Map> specDetailList = JSONUtil.parseArray(product.getSpecDetailList()).toList(Map.class);

                            // 解析规格字符串，格式如："黑色 / 36"
                            String[] specParts = item.getProductSpec().split(" / ");
                            if (specParts.length >= 2) {
                                String color = specParts[0].trim();
                                String size = specParts[1].trim();

                                // 查找匹配的规格价格
                                for (Map specDetail : specDetailList) {
                                    String specValue = (String) specDetail.get("specValue");
                                    String subSpecValue = (String) specDetail.get("subSpecValue");

                                    if (color.equals(specValue) && size.equals(subSpecValue)) {
                                        Object priceObj = specDetail.get("price");
                                        if (priceObj != null) {
                                            expectedPrice = new BigDecimal(priceObj.toString());
                                            log.info("找到规格价格: 颜色={}, 尺码={}, 价格={}", color, size, expectedPrice);
                                            break;
                                        }
                                    }
                                }
                            }
                        } catch (Exception e) {
                            log.warn("解析规格价格失败，使用默认价格: {}", e.getMessage());
                        }
                    }

                    // 比较价格（允许0.01的误差，避免浮点数精度问题）
                    BigDecimal priceDiff = itemPrice.subtract(expectedPrice).abs();
                    if (priceDiff.compareTo(new BigDecimal("0.01")) > 0) {
                        log.warn("价格不匹配: 前端传递={}, 后端期望={}, 商品ID={}", itemPrice, expectedPrice, product.getId());
                        throw new BusinessException(400, "商品价格已变更，请刷新重试");
                    }
                    // 4. 累计总金额
                    totalAmount = totalAmount.add(itemPrice.multiply(new BigDecimal(item.getQuantity())));
                    // 记录首个商品信息，用于兼容旧字段
                    if (firstProductId == null) {
                        firstProductId = product.getId();
                        firstProductName = product.getDescription();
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
                        firstProductImage = resolvePackageIconUrl(adminPackage.getIconDocId());
                        totalAmount = adminPackage.getPrice().multiply(BigDecimal.valueOf(firstItem.getQuantity()));
                    } else if (dto.getOrderType() == OrderType.AGENT.getCode()) {
                        // 代理商套餐订单
                        AdminPackageCard packageCard = packageCardService.getById(firstItem.getProductId());
                        if (packageCard == null) {
                            throw new BusinessException(400, "代理商套餐不存在，ID: " + firstItem.getProductId());
                        }
                        firstProductId = firstItem.getProductId();
                        firstProductName = packageCard.getPackageName();
                        firstProductImage = packageCard.getPackageImage();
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
                        firstProductImage = resolvePackageIconUrl(adminPackage.getIconDocId());
                        totalAmount = adminPackage.getPrice().multiply(BigDecimal.valueOf(firstItem.getQuantity()));
                    } else if (dto.getOrderType() == OrderType.AGENT_CARD_PURCHASE.getCode()) {
                        // 代理商卡密购买订单
                        AdminPackageCard packageCard = packageCardService.getById(firstItem.getProductId());
                        if (packageCard == null) {
                            throw new BusinessException(400, "代理商套餐不存在，ID: " + firstItem.getProductId());
                        }
                        firstProductId = firstItem.getProductId();
                        firstProductName = packageCard.getPackageName();
                        firstProductImage = packageCard.getPackageImage();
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
            order.setOrderStatus(OrderStatus.WAIT_PAY.getCode()); // 待付款
            order.setAddressId(dto.getAddressId());
            order.setRemark(dto.getBuyerRemark());
            order.setCreateTime(LocalDateTime.now());
            order.setUpdateTime(LocalDateTime.now());
            order.setDeleted(0);


            // 收货地址信息获取与JSON存储
            try {
                UserAddress addr = userAddressMapper.selectById(dto.getAddressId());
                if (addr != null && addr.getUserId().equals(userId)) {
                    Map<String, Object> rec = new LinkedHashMap<>();
                    rec.put("name", addr.getName());
                    rec.put("phone", addr.getPhone());
                    rec.put("province", addr.getProvince());
                    rec.put("city", addr.getCity());
                    rec.put("area", addr.getArea());
                    rec.put("address", addr.getAddress());
                    order.setReceiverInfo(JSON.writeValueAsString(rec));
                }
            } catch (Exception e) {
                log.warn("写入收货人信息失败 orderNo={}, addressId={}, err={}", orderNo, dto.getAddressId(), e.getMessage());
            }

            orderInfoMapper.insert(order);

            // 7. 写入订单项 & 原子扣减库存
            if (dto.getOrderType() == OrderType.PRODUCT.getCode()) {
                for (OrderCreateDTO.OrderItemDTO item : dto.getItems()) {
                    Product product = productService.getProductById(item.getProductId());
                    BigDecimal itemPrice = new BigDecimal(item.getPrice());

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
                                    JSONArray imageArray = new JSONArray();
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
                                List<Long> docIds = cn.hutool.json.JSONUtil.toList(
                                        cn.hutool.json.JSONUtil.parseArray(product.getImageDocIds()), Long.class);
                                if (!docIds.isEmpty()) {
                                    Map<Long, String> urlMap = sysDocService.resolveAccessUrlByIds(docIds);
                                    List<String> urls = new ArrayList<>();
                                    for (Long docId : docIds) {
                                        String url = urlMap.get(docId);
                                        if (StrUtil.isNotBlank(url)) {
                                            urls.add(url);
                                        }
                                    }
                                    if (!urls.isEmpty()) {
                                        productImage = cn.hutool.json.JSONUtil.toJsonStr(urls);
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
                        oi.setOriginalPrice(product.getPriceNum());
                        oi.setSellerId(product.getCreateUserId());
                        // 查询卖家信息
                        User seller = userMapper.selectById(product.getCreateUserId());
                        if (seller != null) {
                            oi.setSellerNickname(seller.getNickname());
                            oi.setSellerAvatar(seller.getAvatarUrl());
                        }
                    }

                    orderItemMapper.insert(oi);
                }
            }


            // 8. 构建响应
            OrderCreateResponseDTO response = new OrderCreateResponseDTO();
            response.setOrderNo(orderNo);
            response.setPayAmount(totalAmount.toString());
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

            // 权限检查：只能查看自己的订单或自己作为卖家的订单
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

            if ("seller".equals(queryDTO.getQueryType())) {
                // 仅查询卖家订单
                if (statusList != null && !statusList.isEmpty()) {
                    result = orderInfoMapper.selectBySellerIdWithStatusList(page, userId, statusList);
                } else {
                    result = orderInfoMapper.selectBySellerIdWithPage(
                            page, userId, queryDTO.getOrderStatus(), queryDTO.getIncludePickupCompleted());
                }
            } else if ("buyer".equals(queryDTO.getQueryType())) {
                // 仅查询买家订单
                if (statusList != null && !statusList.isEmpty()) {
                    result = orderInfoMapper.selectByUserIdWithStatusList(page, userId, statusList);
                } else {
                    result = orderInfoMapper.selectByUserIdWithPage(
                            page, userId, queryDTO.getOrderStatus(), queryDTO.getIncludePickupCompleted());
                }
            } else {
                // 查询所有订单（买家订单+卖家订单）
                result = orderInfoMapper.selectByUserIdOrSellerIdWithPage(page, userId, queryDTO.getOrderStatus());
            }

            List<OrderDetailDTO> orderList = result.getRecords().stream()
                    .map(this::convertToDetailDTO)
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
    @Transactional(rollbackFor = Exception.class)
    public boolean shipOrder(Long sellerId, UpdateLogisticsDTO dto) {
        try {
            String orderNo = dto.getOrderNo();
            log.info("卖家{}发货/修改物流，订单号:{}, 物流公司:{}, 单号:{}",
                    sellerId, orderNo, dto.getLogisticsCompany(), dto.getTrackingNo());

            OrderInfo order = orderInfoMapper.selectByOrderNo(orderNo);
            if (order == null) {
                throw new BusinessException(400, "订单不存在");
            }

            // 权限检查
            if (!order.getSellerId().equals(sellerId)) {
                throw new BusinessException(403, "无权限操作此订单");
            }

            // 状态检查：待发货或待收货的订单可以操作
            int status = order.getOrderStatus();
            if (status == OrderStatus.WAIT_SHIP.getCode()) {
                // 第一次发货：更新状态和物流信息
                order.setOrderStatus(OrderStatus.WAIT_RECEIVE.getCode());
                order.setShipTime(LocalDateTime.now());
                log.info("订单{}首次发货", orderNo);
            } else if (status == OrderStatus.WAIT_RECEIVE.getCode()) {
                // 修改物流：只更新物流信息
                log.info("订单{}修改物流信息", orderNo);
            } else {
                throw new BusinessException(400, "订单状态不允许操作");
            }

            // 更新物流信息
            order.setLogisticsCompany(dto.getLogisticsCompany());
            order.setTrackingNo(dto.getTrackingNo());
            order.setUpdateTime(LocalDateTime.now());
            orderInfoMapper.updateById(order);

            // 首次发货时通过微信发货信息管理接口上报（自动推送"已发货"服务通知给买家）
            if (status == OrderStatus.WAIT_SHIP.getCode() && pushNotificationService != null) {
                try {
                    String productName = getOrderProductName(orderNo);
                    pushNotificationService.sendPhysicalShippingUpload(
                            order.getUserId(),
                            order.getTransactionId(),
                            orderNo,
                            productName,
                            dto.getLogisticsCompany(),
                            dto.getTrackingNo());
                } catch (Exception e) {
                    log.warn("发货上报失败，不影响发货流程: orderNo={}", orderNo, e);
                }
            }

            log.info("卖家{}成功操作，订单号:{}", sellerId, orderNo);
            return true;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("发货/修改物流失败", e);
            throw new BusinessException(500, "操作失败: " + e.getMessage());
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

            log.info("用户{}申请退款，订单号:{}，金额:{}，类型:{}，原因:{}，凭证图片:{}",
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
                JSONObject refundInfo = new JSONObject();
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
                            JSONObject oldRefundInfo = JSONUtil.parseObj(order.getRemark());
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

            log.info("用户{}{}，订单号:{}，退款信息已保存",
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
    public boolean approveRefund(Long sellerId, String orderNo) {
        try {
            log.info("卖家{}同意退款，订单号:{}", sellerId, orderNo);

            OrderInfo order = orderInfoMapper.selectByOrderNo(orderNo);
            if (order == null) {
                throw new BusinessException(400, "订单不存在");
            }

            // 权限检查：只有卖家可以同意退款
            if (!order.getSellerId().equals(sellerId)) {
                throw new BusinessException(403, "无权限操作此订单");
            }

            // 状态检查：只有退款中的订单可以审核
            if (order.getOrderStatus() != OrderStatus.REFUNDING.getCode()) {
                throw new BusinessException(400, "订单状态不允许审核退款");
            }

            // 获取退款金额和退款类型
            BigDecimal refundAmount = order.getTotalAmount();
            String refundType = "仅退款"; // 默认为仅退款

            // 解析 remark 中的退款信息
            if (order.getRemark() != null && !order.getRemark().isEmpty()) {
                try {
                    JSONObject remarkJson = JSONUtil.parseObj(order.getRemark());
                    if (remarkJson.containsKey("amount")) {
                        String amountStr = remarkJson.getStr("amount");
                        if (amountStr != null && !amountStr.isEmpty()) {
                            refundAmount = new BigDecimal(amountStr);
                        }
                    }
                    // 获取退款类型
                    if (remarkJson.containsKey("type")) {
                        refundType = remarkJson.getStr("type");
                    }
                } catch (Exception e) {
                    log.warn("解析退款信息失败，使用默认值", e);
                }
            }

            log.info("退款类型: {}", refundType);

            // 根据退款类型决定处理方式
            if ("退货退款".equals(refundType)) {
                // 退货退款：卖家同意后，订单状态变为"待买家退货"
                log.info("退货退款流程：卖家同意，等待买家退货");
                order.setOrderStatus(OrderStatus.WAIT_BUYER_RETURN.getCode());
                order.setUpdateTime(LocalDateTime.now());

                // 记录卖家同意时间
                try {
                    JSONObject remarkJson = new JSONObject();
                    if (order.getRemark() != null && !order.getRemark().isEmpty()) {
                        remarkJson = JSONUtil.parseObj(order.getRemark());
                    }
                    remarkJson.set("approveTime", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
                    remarkJson.set("approveType", "退货退款");
                    order.setRemark(remarkJson.toString());
                } catch (Exception e) {
                    log.warn("保存同意退款时间失败", e);
                }

                orderInfoMapper.updateById(order);
                log.info("订单状态已更新为'待买家退货'(10)");

            } else {
                // 仅退款：直接退款到买家账户
                log.info("仅退款流程：直接退款");

                try {
                    // 退款到买家的钱包账户（账户类型1为主账户）
                    walletService.processOrderRefund(
                        order.getUserId(),
                        1,
                        orderNo,
                        "订单退款",
                        refundAmount.toString()
                    );
                    log.info("退款金额{}已返回到买家{}的账户", refundAmount, order.getUserId());
                } catch (Exception e) {
                    log.error("退款到买家账户失败", e);
                    throw new BusinessException(500, "退款失败: " + e.getMessage());
                }

                // 更新订单状态为已退款
                order.setOrderStatus(OrderStatus.REFUNDED.getCode());
                order.setUpdateTime(LocalDateTime.now());

                // 在 remark 中记录同意退款的时间
                try {
                    JSONObject remarkJson = new JSONObject();
                    if (order.getRemark() != null && !order.getRemark().isEmpty()) {
                        remarkJson = JSONUtil.parseObj(order.getRemark());
                    }
                    remarkJson.set("approveTime", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
                    remarkJson.set("refundedAmount", refundAmount.toString());
                    order.setRemark(remarkJson.toString());
                } catch (Exception e) {
                    log.warn("保存同意退款时间失败", e);
                }

                orderInfoMapper.updateById(order);
            }

            log.info("卖家{}成功同意退款，订单号:{}，退款金额:{}", sellerId, orderNo, refundAmount);
            return true;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("同意退款失败", e);
            throw new BusinessException(500, "同意退款失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean rejectRefund(Long sellerId, String orderNo, String reason) {
        try {
            log.info("卖家{}拒绝退款，订单号:{}，原因:{}", sellerId, orderNo, reason);

            OrderInfo order = orderInfoMapper.selectByOrderNo(orderNo);
            if (order == null) {
                throw new BusinessException(400, "订单不存在");
            }

            // 权限检查：只有卖家可以拒绝退款
            if (!order.getSellerId().equals(sellerId)) {
                throw new BusinessException(403, "无权限操作此订单");
            }

            // 状态检查：只有退款中的订单可以审核
            if (order.getOrderStatus() != OrderStatus.REFUNDING.getCode()) {
                throw new BusinessException(400, "订单状态不允许审核退款");
            }

            // 恢复订单到已完成状态
            order.setOrderStatus(OrderStatus.COMPLETED.getCode());
            order.setUpdateTime(LocalDateTime.now());

            // 保存拒绝原因到 remark 字段
            if (reason != null && !reason.isEmpty()) {
                try {
                    // 解析现有的 remark JSON
                    JSONObject remarkJson = new JSONObject();
                    if (order.getRemark() != null && !order.getRemark().isEmpty()) {
                        remarkJson = JSONUtil.parseObj(order.getRemark());
                    }

                    // 添加拒绝原因和时间
                    remarkJson.set("rejectReason", reason);
                    remarkJson.set("rejectTime", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));

                    order.setRemark(remarkJson.toString());
                } catch (Exception e) {
                    log.warn("保存拒绝原因到remark失败", e);
                }
            }

            orderInfoMapper.updateById(order);

            log.info("卖家{}成功拒绝退款，订单号:{}", sellerId, orderNo);
            return true;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("拒绝退款失败", e);
            throw new BusinessException(500, "拒绝退款失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateLogistics(Long sellerId, UpdateLogisticsDTO dto) {
        try {
            log.info("卖家{}更新物流信息，订单号:{}", sellerId, dto.getOrderNo());

            // 验证参数
            if (StrUtil.isBlank(dto.getOrderNo())) {
                throw new BusinessException(400, "订单号不能为空");
            }
            if (StrUtil.isBlank(dto.getLogisticsCompany())) {
                throw new BusinessException(400, "快递公司不能为空");
            }
            if (StrUtil.isBlank(dto.getTrackingNo())) {
                throw new BusinessException(400, "快递单号不能为空");
            }

            // 查询订单
            OrderInfo order = orderInfoMapper.selectByOrderNo(dto.getOrderNo());
            if (order == null) {
                throw new BusinessException(400, "订单不存在");
            }

            // 权限检查：只有卖家可以修改物流信息
            if (!order.getSellerId().equals(sellerId)) {
                throw new BusinessException(403, "无权限操作此订单");
            }

            // 状态检查：只有已发货（待收货）的订单可以修改物流信息
            if (order.getOrderStatus() != OrderStatus.WAIT_RECEIVE.getCode()) {
                throw new BusinessException(400, "只有已发货的订单可以修改物流信息");
            }

            // 更新物流信息
            order.setLogisticsCompany(dto.getLogisticsCompany());
            order.setTrackingNo(dto.getTrackingNo());
            order.setUpdateTime(LocalDateTime.now());
            orderInfoMapper.updateById(order);

            log.info("卖家{}成功更新物流信息，订单号:{}，快递公司:{}，快递单号:{}",
                    sellerId, dto.getOrderNo(), dto.getLogisticsCompany(), dto.getTrackingNo());
            return true;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("更新物流信息失败", e);
            throw new BusinessException(500, "更新物流信息失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean buyerShipReturn(Long userId, String orderNo, String logisticsCompany, String trackingNo, String returnAddress) {
        try {
            log.info("买家{}填写退货物流，订单号:{}，物流公司:{}，单号:{}", userId, orderNo, logisticsCompany, trackingNo);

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

            log.info("买家{}成功填写退货物流，订单号:{}，状态已更新为'待卖家收货'(11)", userId, orderNo);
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
    public boolean sellerConfirmReturn(Long sellerId, String orderNo) {
        try {
            log.info("卖家{}确认收到退货，订单号:{}", sellerId, orderNo);

            OrderInfo order = orderInfoMapper.selectByOrderNo(orderNo);
            if (order == null) {
                throw new BusinessException(400, "订单不存在");
            }

            // 权限检查：只有卖家可以确认收货
            if (!order.getSellerId().equals(sellerId)) {
                throw new BusinessException(403, "无权限操作此订单");
            }

            // 状态检查：只有"待卖家收货"(11)的订单可以确认收货
            if (order.getOrderStatus() != OrderStatus.WAIT_SELLER_CONFIRM.getCode()) {
                throw new BusinessException(400, "当前订单状态不允许确认收货");
            }

            // 获取退款金额
            BigDecimal refundAmount = order.getTotalAmount();
            if (order.getRemark() != null && !order.getRemark().isEmpty()) {
                try {
                    JSONObject remarkJson = JSONUtil.parseObj(order.getRemark());
                    if (remarkJson.containsKey("amount")) {
                        String amountStr = remarkJson.getStr("amount");
                        if (amountStr != null && !amountStr.isEmpty()) {
                            refundAmount = new BigDecimal(amountStr);
                        }
                    }
                } catch (Exception e) {
                    log.warn("解析退款金额失败，使用订单总金额", e);
                }
            }

            // 执行退款到买家账户
            try {
                walletService.processOrderRefund(
                    order.getUserId(),
                    1,
                    orderNo,
                    "退货退款",
                    refundAmount.toString()
                );
                log.info("退货退款成功：退款金额{}已返回到买家{}的账户", refundAmount, order.getUserId());
            } catch (Exception e) {
                log.error("退款到买家账户失败", e);
                throw new BusinessException(500, "退款失败: " + e.getMessage());
            }

            // 更新订单状态为已退款
            order.setOrderStatus(OrderStatus.REFUNDED.getCode());
            order.setUpdateTime(LocalDateTime.now());

            // 记录卖家确认收货时间和退款金额
            try {
                JSONObject remarkJson = new JSONObject();
                if (order.getRemark() != null && !order.getRemark().isEmpty()) {
                    remarkJson = JSONUtil.parseObj(order.getRemark());
                }
                remarkJson.set("sellerConfirmTime", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
                remarkJson.set("refundedAmount", refundAmount.toString());
                order.setRemark(remarkJson.toString());
            } catch (Exception e) {
                log.warn("保存卖家确认时间失败", e);
            }

            orderInfoMapper.updateById(order);

            log.info("卖家{}确认收货并退款成功，订单号:{}，退款金额:{}", sellerId, orderNo, refundAmount);
            return true;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("卖家确认收货并退款失败", e);
            throw new BusinessException(500, "确认收货并退款失败: " + e.getMessage());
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
            // 逻辑删除：先标记订单项，再标记订单
            UpdateWrapper<OrderItem> iu =
                    new UpdateWrapper<>();
            iu.set("deleted", 1).eq("order_no", orderNo);
            int itemRows = orderItemMapper.update(new OrderItem(), iu);

            UpdateWrapper<OrderInfo> ou =
                    new UpdateWrapper<>();
            ou.set("deleted", 1).eq("order_no", orderNo).eq("user_id", userId);
            int rows = orderInfoMapper.update(new OrderInfo(), ou);

            log.info("用户{}逻辑删除订单{}完成，orderRows={}, itemRows={}", userId, orderNo, rows, itemRows);
            return rows > 0;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("删除订单失败", e);
            throw new BusinessException(500, "删除订单失败: " + e.getMessage());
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
    public Result<JSONObject> verifyOrder(OrderCreateDTO dto) {
        JSONObject result = new JSONObject();
        result.set("variation", false);
        User user = userMapper.selectById(SecurityUserUtil.currentUserIdOrNull());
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
                                totalAmount = totalAmount.add(repairAmount);
                                result.set("variation", true);
                                result.set("repairAmount", totalAmount);
                            }
                        }
                    }
                }
            } else {
                throw new RuntimeException("订单项不能为空");
            }
        }
        return Result.success(result);
    }

    /**
     * 转换为订单详情DTO
     */
    private OrderDetailDTO convertToDetailDTO(OrderInfo order) {
        OrderDetailDTO dto = new OrderDetailDTO();
        dto.setId(order.getId());
        dto.setOrderNo(order.getOrderNo());
        dto.setUserId(order.getUserId());
        dto.setSellerId(order.getSellerId());
        // 填充聚合字段（可选），兼容旧前端
        // 多商品改造后，单品字段不再直接使用
        // 组装items列表
        try {
            List<OrderItem> items = orderItemMapper.selectByOrderNo(order.getOrderNo());
            if (items != null) {
                // 收集需要补全图片/名称的商品ID
                List<Long> needFixProductIds = items.stream()
                        .filter(it -> it.getProductId() != null &&
                                (StrUtil.isBlank(it.getProductName()) ||
                                 StrUtil.isBlank(it.getProductImage()) || "[]".equals(it.getProductImage())))
                        .map(OrderItem::getProductId)
                        .distinct()
                        .collect(Collectors.toList());
                log.info("订单{}需要补全商品信息的productIds: {}", order.getOrderNo(), needFixProductIds);

                // 批量查询需要补全的商品
                Map<Long, Product> productFixMap = Collections.emptyMap();
                if (!needFixProductIds.isEmpty()) {
                    productFixMap = productMapper.selectBatchIds(needFixProductIds).stream()
                            .collect(Collectors.toMap(Product::getId, p -> p));
                    log.info("订单{}批量查询商品结果: {} 条, ids: {}", order.getOrderNo(), productFixMap.size(), productFixMap.keySet());
                }

                List<OrderDetailDTO.OrderItemDTO> dtoItems = new ArrayList<>();
                for (OrderItem it : items) {
                    OrderDetailDTO.OrderItemDTO od = new OrderDetailDTO.OrderItemDTO();
                    od.setId(it.getId());
                    od.setProductId(it.getProductId());
                    od.setProductName(it.getProductName());
                    od.setProductImage(it.getProductImage());
                    od.setProductSpec(it.getProductSpec());
                    od.setQuantity(it.getQuantity());
                    od.setUnitPrice(it.getUnitPrice());
                    od.setTotalAmount(it.getTotalAmount());

                    // 补全空的商品名称和图片
                    Product fixProduct = it.getProductId() != null ? productFixMap.get(it.getProductId()) : null;
                    if (fixProduct != null) {
                        log.info("订单项补全: productId={}, 当前name='{}', 当前image='{}', 商品name='{}', 商品desc='{}', 商品imageList='{}', 商品mainImage='{}', 商品imageDocIds='{}'",
                                it.getProductId(), od.getProductName(), od.getProductImage(),
                                fixProduct.getName(), fixProduct.getDescription(), fixProduct.getImageList(),
                                fixProduct.getMainImage(), fixProduct.getImageDocIds());
                        // 补全名称
                        if (StrUtil.isBlank(od.getProductName())) {
                            String name = fixProduct.getName();
                            if (StrUtil.isNotBlank(name)) {
                                od.setProductName(name);
                            } else if (StrUtil.isNotBlank(fixProduct.getDescription())) {
                                od.setProductName(fixProduct.getDescription());
                            }
                        }
                        // 补全图片
                        if (StrUtil.isBlank(od.getProductImage()) || "[]".equals(od.getProductImage())) {
                            String imageList = fixProduct.getImageList();
                            if (StrUtil.isNotBlank(imageList) && !"[]".equals(imageList.trim())) {
                                od.setProductImage(imageList);
                            } else if (StrUtil.isNotBlank(fixProduct.getMainImage())) {
                                od.setProductImage("[\"" + fixProduct.getMainImage() + "\"]");
                            } else {
                                // 通过imageDocIds解析
                                try {
                                    String docIdsStr = fixProduct.getImageDocIds();
                                    if (StrUtil.isNotBlank(docIdsStr) && !"[]".equals(docIdsStr.trim())) {
                                        List<Long> docIds = cn.hutool.json.JSONUtil.toList(
                                                cn.hutool.json.JSONUtil.parseArray(docIdsStr), Long.class);
                                        if (!docIds.isEmpty()) {
                                            Map<Long, String> urlMap = sysDocService.resolveAccessUrlByIds(docIds);
                                            List<String> urls = new ArrayList<>();
                                            for (Long docId : docIds) {
                                                String url = urlMap.get(docId);
                                                if (StrUtil.isNotBlank(url)) urls.add(url);
                                            }
                                            if (!urls.isEmpty()) {
                                                od.setProductImage(cn.hutool.json.JSONUtil.toJsonStr(urls));
                                            }
                                        }
                                    }
                                } catch (Exception e) {
                                    log.warn("订单查询补全商品图片失败, productId: {}", fixProduct.getId(), e);
                                }
                            }
                        }
                        // 补全规格中的null值
                        String spec = od.getProductSpec();
                        if (spec != null && spec.contains("null")) {
                            StringBuilder cleanSpec = new StringBuilder();
                            for (String part : spec.split("\\|")) {
                                if (part != null && !part.contains("null")) {
                                    if (cleanSpec.length() > 0) cleanSpec.append("|");
                                    cleanSpec.append(part);
                                }
                            }
                            od.setProductSpec(cleanSpec.length() > 0 ? cleanSpec.toString() : "");
                        }
                    }

                    dtoItems.add(od);
                }
                dto.setItems(dtoItems);
                // 组装多包裹
                try {
                    List<OrderPackage> packs = orderPackageMapper.selectByOrderNo(order.getOrderNo());
                    if (packs != null && !packs.isEmpty()) {
                        Map<Long, OrderDetailDTO.OrderItemDTO> map =
                                dtoItems.stream().filter(x -> x.getId() != null)
                                        .collect(java.util.stream.Collectors.toMap(
                                                OrderDetailDTO.OrderItemDTO::getId,
                                                java.util.function.Function.identity(), (a, b) -> a));
                        List<OrderDetailDTO.PackageDTO> pkgDtos = new ArrayList<>();
                        for (OrderPackage p : packs) {
                            OrderDetailDTO.PackageDTO pd = new OrderDetailDTO.PackageDTO();
                            pd.setLogisticsCompany(p.getLogisticsCompany());
                            pd.setTrackingNo(p.getTrackingNo());
                            List<OrderPackageItem> rels = orderPackageItemMapper.selectByPackageId(p.getId());
                            List<OrderDetailDTO.OrderItemDTO> plist = new ArrayList<>();
                            if (rels != null) {
                                for (OrderPackageItem r : rels) {
                                    OrderDetailDTO.OrderItemDTO found = map.get(r.getOrderItemId());
                                    if (found != null) plist.add(found);
                                }
                            }
                            pd.setItems(plist);
                            pkgDtos.add(pd);
                        }
                        dto.setPackages(pkgDtos);
                    }
                } catch (Exception e2) {
                    log.warn("组装订单多包裹失败, orderNo: {}", order.getOrderNo(), e2);
                }

            }
        } catch (Exception e) {
            log.error("组装订单items失败, orderNo: {}", order.getOrderNo(), e);
        }
        // 聚合总金额
        dto.setTotalAmount(order.getTotalAmount());
        dto.setShippingFee(order.getShippingFee());
        dto.setOrderStatus(order.getOrderStatus());
        dto.setOrderType(order.getOrderType() != null ? order.getOrderType() : 1);
        dto.setOrderStatusDesc(getOrderStatusDesc(order.getOrderStatus()));
        dto.setPayTime(order.getPayTime() != null ? order.getPayTime().format(FORMATTER) : null);
        dto.setShipTime(order.getShipTime() != null ? order.getShipTime().format(FORMATTER) : null);
        dto.setReceiveTime(order.getReceiveTime() != null ? order.getReceiveTime().format(FORMATTER) : null);
        dto.setCancelTime(order.getCancelTime() != null ? order.getCancelTime().format(FORMATTER) : null);
        dto.setCancelReason(order.getCancelReason());

        // 设置实际已退款金额（用于计算可退余额）
        dto.setRefundedAmount(order.getRefundAmount() != null ? order.getRefundAmount() : BigDecimal.ZERO);

        // 解析退款信息（从remark字段中提取）
        if (order.getOrderStatus() != null &&
                (order.getOrderStatus() == OrderStatus.REFUNDING.getCode() ||
                        order.getOrderStatus() == OrderStatus.REFUNDED.getCode())) {
            try {
                if (order.getRemark() != null && !order.getRemark().isEmpty()) {
                    JSONObject refundInfo = JSONUtil.parseObj(order.getRemark());
                    dto.setRefundReason(refundInfo.getStr("reason", order.getCancelReason()));
                    dto.setRefundType("退货退款".equals(refundInfo.getStr("type")) ? 2 : 1);
                    dto.setRefundDescription(refundInfo.getStr("description", ""));
                    dto.setRefundProofImages(refundInfo.getStr("proofImages", ""));
                    String amountStr = refundInfo.getStr("amount");
                    if (amountStr != null) {
                        dto.setRefundAmount(new BigDecimal(amountStr));
                    } else {
                        dto.setRefundAmount(order.getTotalAmount());
                    }
                    dto.setRefundTime(refundInfo.getStr("time"));
                } else {
                    // 如果remark为空，使用默认值
                    dto.setRefundReason(order.getCancelReason() != null ? order.getCancelReason() : "与卖家协商一致");
                    dto.setRefundType(1);
                    dto.setRefundDescription("");
                    dto.setRefundProofImages("");
                    dto.setRefundAmount(order.getTotalAmount());
                    dto.setRefundTime(order.getUpdateTime().format(FORMATTER));
                }
            } catch (Exception e) {
                log.warn("解析退款信息失败", e);
                // 解析失败时使用默认值
                dto.setRefundReason(order.getCancelReason() != null ? order.getCancelReason() : "与卖家协商一致");
                dto.setRefundType(1);
                dto.setRefundDescription("");
                dto.setRefundProofImages("");
                dto.setRefundAmount(order.getTotalAmount());
                dto.setRefundTime(order.getUpdateTime().format(FORMATTER));
            }
        }

        dto.setAddressId(order.getAddressId());
        dto.setReceiverInfo(order.getReceiverInfo());
        dto.setRemark(order.getRemark());
        // 物流字段兜底
        dto.setLogisticsCompany(order.getLogisticsCompany());
        dto.setTrackingNo(order.getTrackingNo());
        if (dto.getPackages() == null) dto.setPackages(Collections.emptyList());
        dto.setCreateTime(order.getCreateTime().format(FORMATTER));
        dto.setUpdateTime(order.getUpdateTime().format(FORMATTER));

        // 填充用户名信息（可选）
        try {
            User buyer = userMapper.selectById(order.getUserId());
            if (buyer != null) {
                dto.setUserName(buyer.getNickname() != null ? buyer.getNickname() : buyer.getUsername());
            }

            User seller = userMapper.selectById(order.getSellerId());
            if (seller != null) {
                dto.setSellerName(seller.getNickname() != null ? seller.getNickname() : seller.getUsername());
            }
        } catch (Exception e) {
            log.warn("填充用户名信息失败", e);
        }

        // 查询卖家的默认地址作为退货地址（仅在退款相关状态时查询）
        if (order.getOrderStatus() != null &&
            (order.getOrderStatus() == OrderStatus.REFUNDING.getCode() ||
             order.getOrderStatus() == OrderStatus.WAIT_BUYER_RETURN.getCode() ||
             order.getOrderStatus() == OrderStatus.WAIT_SELLER_CONFIRM.getCode() ||
             order.getOrderStatus() == OrderStatus.REFUNDED.getCode())) {
            try {
                // 查询卖家的默认发货/退货地址
                QueryWrapper<UserAddress> wrapper =
                    new QueryWrapper<>();
                wrapper.eq("user_id", order.getSellerId())
                       .eq("address_type", 1)
                       .eq("is_default", 1)
                       .eq("deleted", 0)
                       .orderByDesc("update_time")
                       .last("limit 1");

                UserAddress sellerAddress = userAddressMapper.selectOne(wrapper);

                if (sellerAddress == null) {
                    // 如果没有默认发货地址，获取第一个发货地址
                    wrapper = new QueryWrapper<>();
                    wrapper.eq("user_id", order.getSellerId())
                           .eq("address_type", 1)
                           .eq("deleted", 0)
                           .orderByDesc("update_time")
                           .last("limit 1");
                    sellerAddress = userAddressMapper.selectOne(wrapper);
                }

                if (sellerAddress != null) {
                    // 构建地址JSON
                    JSONObject addressJson = new JSONObject();
                    addressJson.set("name", sellerAddress.getName());
                    addressJson.set("phone", sellerAddress.getPhone());
                    addressJson.set("province", sellerAddress.getProvince());
                    addressJson.set("city", sellerAddress.getCity());
                    addressJson.set("area", sellerAddress.getArea());
                    addressJson.set("address", sellerAddress.getAddress());

                    dto.setSellerReturnAddress(addressJson.toString());
                    log.info("订单{}的卖家退货地址: {}", order.getOrderNo(), addressJson.toString());
                }
            } catch (Exception e) {
                log.warn("查询卖家退货地址失败", e);
            }
        }

        return dto;
    }

    /**
     * 获取订单状态描述
     */
    private String getOrderStatusDesc(Integer status) {
        if (status == null) return "未知";
        switch (status) {
            case 0:
                return "待付款";
            case 1:
                return "待发货";
            case 2:
                return "待收货";
            case 3:
                return "已完成";
            case 4:
                return "已取消";
            case 5:
                return "退款中";
            case 6:
                return "已退款";
            default:
                return "未知";
        }
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveShipInfo(Long sellerId, SaveShipInfoDTO dto) {
        try {
            if (dto == null || StrUtil.isBlank(dto.getOrderNo())) {
                throw new BusinessException(400, "参数错误: orderNo 不能为空");
            }
            String orderNo = dto.getOrderNo();
            OrderInfo order = orderInfoMapper.selectByOrderNo(orderNo);
            if (order == null) throw new BusinessException(400, "订单不存在");
            if (!order.getSellerId().equals(sellerId)) throw new BusinessException(403, "无权限");
            if (order.getOrderStatus() == null || order.getOrderStatus() != OrderStatus.WAIT_SHIP.getCode()) {
                throw new BusinessException(409, "仅待发货订单可保存发货信息");
            }

            // 保存发货人信息到订单表
            if (dto.getSenderInfo() != null) {
                SaveShipInfoDTO.SenderInfo sender = dto.getSenderInfo();
                // 将发货人信息保存到订单的备注字段或扩展字段中
                // 这里可以创建一个JSON对象存储发货人信息
                String senderInfoJson = JSONUtil.toJsonStr(sender);
                order.setRemark(senderInfoJson); // 使用备注字段存储发货人信息
                order.setUpdateTime(LocalDateTime.now());
                orderInfoMapper.updateById(order);
            }

            log.info("卖家{}保存发货信息成功，订单号:{}", sellerId, orderNo);
            return true;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("保存发货信息失败", e);
            throw new BusinessException(500, "保存发货信息失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean shipOrderWithPackages(Long sellerId, ShipPackagesDTO dto) {
        try {
            if (dto == null || StrUtil.isBlank(dto.getOrderNo())) {
                throw new BusinessException(400, "参数错误: orderNo 不能为空");
            }
            String orderNo = dto.getOrderNo();
            OrderInfo order = orderInfoMapper.selectByOrderNo(orderNo);
            if (order == null) throw new BusinessException(400, "订单不存在");
            if (!order.getSellerId().equals(sellerId)) throw new BusinessException(403, "无权限");
            if (order.getOrderStatus() == null ||
                (order.getOrderStatus() != OrderStatus.WAIT_SHIP.getCode()
                 && order.getOrderStatus() != OrderStatus.WAIT_RECEIVE.getCode())) {
                throw new BusinessException(409, "仅待发货或待收货订单可操作");
            }
            boolean isEdit = order.getOrderStatus() == OrderStatus.WAIT_RECEIVE.getCode();

            // 查询订单项并建立校验集
            List<OrderItem> items = orderItemMapper.selectByOrderNo(orderNo);
            Set<Long> allowIds = new HashSet<>();
            for (OrderItem it : items) if (it.getId() != null) allowIds.add(it.getId());

            List<ShipPackagesDTO.PackageDTO> packages = dto.getPackages();

            // 修改物流时：更新旧包裹数据，不新增
            if (isEdit && packages != null && !packages.isEmpty()) {
                List<OrderPackage> oldPackages = orderPackageMapper.selectList(
                    new QueryWrapper<OrderPackage>().eq("order_no", orderNo).eq("deleted", 0));

                // 更新已有包裹的物流信息
                for (int i = 0; i < packages.size(); i++) {
                    ShipPackagesDTO.PackageDTO p = packages.get(i);
                    if (i < oldPackages.size()) {
                        // 更新已有包裹
                        OrderPackage oldPkg = oldPackages.get(i);
                        oldPkg.setLogisticsCompany(StrUtil.emptyToNull(p.getLogisticsCompany()));
                        oldPkg.setTrackingNo(StrUtil.emptyToNull(p.getTrackingNo()));
                        oldPkg.setUpdateTime(LocalDateTime.now());
                        orderPackageMapper.updateById(oldPkg);
                    } else {
                        // 多出来的包裹新增
                        OrderPackage op = new OrderPackage();
                        op.setOrderNo(orderNo);
                        op.setLogisticsCompany(StrUtil.emptyToNull(p.getLogisticsCompany()));
                        op.setTrackingNo(StrUtil.emptyToNull(p.getTrackingNo()));
                        op.setCreateTime(LocalDateTime.now());
                        op.setUpdateTime(LocalDateTime.now());
                        op.setDeleted(0);
                        orderPackageMapper.insert(op);
                    }
                }
            } else if (packages != null) {
                for (ShipPackagesDTO.PackageDTO p : packages) {
                    // 首次发货：写入包裹
                    OrderPackage op = new OrderPackage();
                    op.setOrderNo(orderNo);
                    op.setLogisticsCompany(StrUtil.emptyToNull(p.getLogisticsCompany()));
                    op.setTrackingNo(StrUtil.emptyToNull(p.getTrackingNo()));
                    op.setCreateTime(LocalDateTime.now());
                    op.setUpdateTime(LocalDateTime.now());
                    op.setDeleted(0);
                    orderPackageMapper.insert(op);

                    // 写入关联的订单项（可选）
                    List<Long> ids = p.getItemIds();
                    if (ids != null && !ids.isEmpty()) {
                        for (Long id : ids) {
                            if (id == null || !allowIds.contains(id)) {
                                throw new BusinessException(400, "包裹包含非法的订单项ID");
                            }
                            OrderPackageItem rel = new OrderPackageItem();
                            rel.setPackageId(op.getId());
                            rel.setOrderItemId(id);
                            rel.setCreateTime(LocalDateTime.now());
                            rel.setUpdateTime(LocalDateTime.now());
                            rel.setDeleted(0);
                            orderPackageItemMapper.insert(rel);
                        }
                    }
                }
            }

            // 更新订单信息
            if (!isEdit) {
                // 首次发货：更新状态和发货时间
                order.setOrderStatus(OrderStatus.WAIT_RECEIVE.getCode());
                order.setShipTime(LocalDateTime.now());
            }
            // 更新物流信息（首次发货和修改都需要）
            if (packages != null && packages.size() == 1) {
                ShipPackagesDTO.PackageDTO p = packages.get(0);
                if (StrUtil.isNotBlank(p.getLogisticsCompany())) {
                    order.setLogisticsCompany(p.getLogisticsCompany());
                }
                if (StrUtil.isNotBlank(p.getTrackingNo())) {
                    order.setTrackingNo(p.getTrackingNo());
                }
            }
            order.setUpdateTime(LocalDateTime.now());
            orderInfoMapper.updateById(order);

            // ========== 微信物流上报（首次发货 + 修改物流都需要更新运单） ==========
            if (wxLogisticsService != null && packages != null && !packages.isEmpty()) {
                try {
                    // 获取第一个有运单号和deliveryId的包裹进行上报
                    ShipPackagesDTO.PackageDTO firstPkg = null;
                    for (ShipPackagesDTO.PackageDTO p : packages) {
                        if (StrUtil.isNotBlank(p.getTrackingNo()) && StrUtil.isNotBlank(p.getDeliveryId())) {
                            firstPkg = p;
                            break;
                        }
                    }

                    if (firstPkg != null) {
                        // 获取买家openid
                        User buyer = userMapper.selectById(order.getUserId());
                        String openid = buyer != null ? buyer.getOpenid() : null;

                        // 解析收件人手机号
                        // TODO: 临时使用固定手机号，后续需要还原
                         String receiverPhone = null;
                         String receiverInfo = order.getReceiverInfo();
                         if (StrUtil.isNotBlank(receiverInfo)) {
                             try {
                                 JSONObject json = JSONUtil.parseObj(receiverInfo);
                                 String phone = json.getStr("phone");
                                 if (StrUtil.isNotBlank(phone)) {
                                     receiverPhone = phone;
                                 }
                             } catch (Exception e) {
                                 log.warn("解析收件人信息失败: {}", e.getMessage());
                             }
                         }


                        // 获取微信支付交易单号：优先从订单获取，否则从支付订单查询
                        String transId = order.getTransactionId();
                        if (StrUtil.isBlank(transId) && StrUtil.isNotBlank(order.getPayOrderNo())) {
                            PaymentOrder payOrder = paymentOrderMapper.selectByPayOrderNo(order.getPayOrderNo());
                            if (payOrder != null) {
                                transId = payOrder.getChannelTradeNo();
                            }
                        }

                        // 构建上报参数
                        if (StrUtil.isNotBlank(openid) && StrUtil.isNotBlank(receiverPhone)
                                && StrUtil.isNotBlank(transId)) {
                            TraceWaybillDTO traceDto = new TraceWaybillDTO();
                            traceDto.setOrderNo(orderNo);
                            traceDto.setOpenid(openid);
                            traceDto.setWaybillId(firstPkg.getTrackingNo());
                            traceDto.setDeliveryId(firstPkg.getDeliveryId());
                            traceDto.setReceiverPhone(receiverPhone);
                            traceDto.setTransId(transId);
                            traceDto.setOrderDetailPath("/pages/order/detail?orderNo=" + orderNo);

                            // 获取商品信息（最多3个）
                            List<OrderItem> orderItems = orderItemMapper.selectByOrderNo(orderNo);
                            if (orderItems != null && !orderItems.isEmpty()) {
                                List<TraceWaybillDTO.GoodsInfo> goodsList = new ArrayList<>();
                                for (OrderItem item : orderItems) {
                                    TraceWaybillDTO.GoodsInfo gi = new TraceWaybillDTO.GoodsInfo();
                                    gi.setGoodsName(item.getProductName());

                                    // 处理商品图片URL：解析JSON数组，取第一张图，拼接完整URL
                                    String imageUrl = null;
                                    String productImageJson = item.getProductImage();
                                    if (StrUtil.isNotBlank(productImageJson)) {
                                        try {
                                            JSONArray imageArr = JSONUtil.parseArray(productImageJson);
                                            if (!imageArr.isEmpty()) {
                                                String relativePath = imageArr.getStr(0);
                                                // /uploads -> /files，拼接域名
                                                String apiBaseUrl = systemConfigService.getApiBaseUrl();
                                                if (StrUtil.isNotBlank(relativePath) && StrUtil.isNotBlank(apiBaseUrl)) {
                                                    if(relativePath.contains(apiBaseUrl)){
                                                        imageUrl = relativePath.replace("/uploads", "/files");
                                                    }else{
                                                        imageUrl = apiBaseUrl + relativePath.replace("/uploads", "/files");
                                                    }
                                                }
                                            }
                                        } catch (Exception e) {
                                            log.warn("解析商品图片JSON失败: {}", e.getMessage());
                                        }
                                    }
                                    // 有有效图片URL则使用，否则使用默认图片
                                    String defaultImg = systemConfigService.getFileBaseUrl() + "/images/avatar/2026/02/10/b32bd51891a24417910268f7c0ac8f33.jpg";
                                    gi.setGoodsImgUrl(StrUtil.isNotBlank(imageUrl) ? imageUrl : defaultImg);

                                    goodsList.add(gi);
                                    if (goodsList.size() >= 3) break;
                                }
                                traceDto.setGoodsInfo(goodsList);
                            }

                            // 调用微信物流上报
                            String waybillToken = wxLogisticsService.traceWaybill(traceDto);
                            if (StrUtil.isNotBlank(waybillToken)) {
                                orderInfoMapper.updateWaybillToken(orderNo, waybillToken, firstPkg.getDeliveryId());
                                log.info("微信物流上报成功，订单号: {}, waybillToken: {}", orderNo, waybillToken);
                            }
                        } else {
                            log.warn("微信物流上报参数不完整，跳过。orderNo: {}, openid: {}, receiverPhone: {}, transId: {}",
                                orderNo, openid != null ? "有" : "无", receiverPhone != null ? "有" : "无", transId != null ? "有" : "无");
                        }
                    }
                } catch (Exception e) {
                    // 物流上报失败不影响发货流程
                    log.error("微信物流上报失败，订单号: {}, 错误: {}", orderNo, e.getMessage());
                }
            }

            // 通过微信发货信息管理接口上报（推送"已发货"服务通知给买家）
            // 修改物流时也尝试上报（微信限制每笔支付单仅一次重新发货机会，失败不影响流程）
            if (pushNotificationService != null) {
                try {
                    String productName = getOrderProductName(orderNo);
                    ShipPackagesDTO.PackageDTO firstPkgDto = dto.getPackages().get(0);
                    pushNotificationService.sendPhysicalShippingUpload(
                            order.getUserId(),
                            order.getTransactionId(),
                            orderNo,
                            productName,
                            firstPkgDto.getDeliveryId(),
                            firstPkgDto.getTrackingNo());
                } catch (Exception e) {
                    log.warn("发货上报失败，不影响流程: orderNo={}, isEdit={}", orderNo, isEdit, e);
                }
            }

            return true;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("发货(多包裹)失败", e);
            throw new BusinessException(500, "发货失败: " + e.getMessage());
        }
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean addPackage(Long sellerId, String orderNo, ShipPackagesDTO.PackageDTO pkg) {
        try {
            OrderInfo order = orderInfoMapper.selectByOrderNo(orderNo);
            if (order == null) throw new BusinessException(400, "订单不存在");
            if (!order.getSellerId().equals(sellerId)) throw new BusinessException(403, "无权限");
            Integer st = order.getOrderStatus();
            if (st == null || !(st == 1 || st == 2))
                throw new BusinessException(409, "仅待发货/已发货订单允许维护包裹");

            // 校验 itemIds 合法性
            Set<Long> allowIds = new HashSet<>();
            for (OrderItem it : orderItemMapper.selectByOrderNo(orderNo))
                if (it.getId() != null) allowIds.add(it.getId());

            OrderPackage op = new OrderPackage();
            op.setOrderNo(orderNo);
            op.setLogisticsCompany(StrUtil.emptyToNull(pkg.getLogisticsCompany()));
            op.setTrackingNo(StrUtil.emptyToNull(pkg.getTrackingNo()));
            op.setCreateTime(LocalDateTime.now());
            op.setUpdateTime(LocalDateTime.now());
            op.setDeleted(0);
            orderPackageMapper.insert(op);

            List<Long> ids = pkg.getItemIds();
            if (ids != null && !ids.isEmpty()) {
                for (Long id : ids) {
                    if (id == null || !allowIds.contains(id))
                        throw new BusinessException(400, "包裹包含非法的订单项ID");
                    OrderPackageItem rel = new OrderPackageItem();
                    rel.setPackageId(op.getId());
                    rel.setOrderItemId(id);
                    rel.setCreateTime(LocalDateTime.now());
                    rel.setUpdateTime(LocalDateTime.now());
                    rel.setDeleted(0);
                    orderPackageItemMapper.insert(rel);
                }
            }
            return true;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("新增包裹失败", e);
            throw new BusinessException(500, "新增包裹失败:" + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updatePackage(Long sellerId, Long packageId, String logisticsCompany, String trackingNo) {
        try {
            OrderPackage op = orderPackageMapper.selectById(packageId);
            if (op == null || (op.getDeleted() != null && op.getDeleted() == 1))
                throw new BusinessException(404, "包裹不存在");
            OrderInfo order = orderInfoMapper.selectByOrderNo(op.getOrderNo());
            if (order == null) throw new BusinessException(400, "订单不存在");
            if (!order.getSellerId().equals(sellerId)) throw new BusinessException(403, "无权限");
            Integer st = order.getOrderStatus();
            if (st == null || !(st == 1 || st == 2))
                throw new BusinessException(409, "仅待发货/已发货订单允许维护包裹");

            if (StrUtil.isNotBlank(logisticsCompany)) op.setLogisticsCompany(logisticsCompany);
            if (StrUtil.isNotBlank(trackingNo)) op.setTrackingNo(trackingNo);
            op.setUpdateTime(LocalDateTime.now());
            return orderPackageMapper.updateById(op) > 0;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("更新包裹失败", e);
            throw new BusinessException(500, "更新包裹失败:" + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deletePackage(Long sellerId, Long packageId) {
        try {
            OrderPackage op = orderPackageMapper.selectById(packageId);
            if (op == null || (op.getDeleted() != null && op.getDeleted() == 1))
                throw new BusinessException(404, "包裹不存在");
            OrderInfo order = orderInfoMapper.selectByOrderNo(op.getOrderNo());
            if (order == null) throw new BusinessException(400, "订单不存在");
            if (!order.getSellerId().equals(sellerId)) throw new BusinessException(403, "无权限");
            Integer st = order.getOrderStatus();
            if (st == null || !(st == 1 || st == 2))
                throw new BusinessException(409, "仅待发货/已发货订单允许维护包裹");

            // 逻辑删除包裹及其明细
            op.setDeleted(1);
            op.setUpdateTime(LocalDateTime.now());
            orderPackageMapper.updateById(op);
            UpdateWrapper<OrderPackageItem> uw =
                    new UpdateWrapper<>();
            uw.set("deleted", 1).eq("package_id", packageId);
            orderPackageItemMapper.update(new OrderPackageItem(), uw);
            return true;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("删除包裹失败", e);
            throw new BusinessException(500, "删除包裹失败:" + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean setPackageItems(Long sellerId, Long packageId, List<Long> itemIds) {
        try {
            OrderPackage op = orderPackageMapper.selectById(packageId);
            if (op == null || (op.getDeleted() != null && op.getDeleted() == 1))
                throw new BusinessException(404, "包裹不存在");
            OrderInfo order = orderInfoMapper.selectByOrderNo(op.getOrderNo());
            if (order == null) throw new BusinessException(400, "订单不存在");
            if (!order.getSellerId().equals(sellerId)) throw new BusinessException(403, "无权限");
            Integer st = order.getOrderStatus();
            if (st == null || !(st == 1 || st == 2))
                throw new BusinessException(409, "仅待发货/已发货订单允许维护包裹");

            // 校验 itemIds
            Set<Long> allowIds = new HashSet<>();
            for (OrderItem it : orderItemMapper.selectByOrderNo(order.getOrderNo()))
                if (it.getId() != null) allowIds.add(it.getId());
            if (itemIds != null) for (Long id : itemIds)
                if (id == null || !allowIds.contains(id)) throw new BusinessException(400, "包含非法的订单项ID");

            // 清空再重建
            UpdateWrapper<OrderPackageItem> uw =
                    new UpdateWrapper<>();
            uw.set("deleted", 1).eq("package_id", packageId);
            orderPackageItemMapper.update(new OrderPackageItem(), uw);
            if (itemIds != null && !itemIds.isEmpty()) {
                for (Long id : itemIds) {
                    OrderPackageItem rel = new OrderPackageItem();
                    rel.setPackageId(packageId);
                    rel.setOrderItemId(id);
                    rel.setCreateTime(LocalDateTime.now());
                    rel.setUpdateTime(LocalDateTime.now());
                    rel.setDeleted(0);
                    orderPackageItemMapper.insert(rel);
                }
            }
            return true;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("设置包裹明细失败", e);
            throw new BusinessException(500, "设置包裹明细失败:" + e.getMessage());
        }
    }

    /**
     * 获取订单商品名称（取第一个商品名，多个商品时追加"等"）
     */
    private String getOrderProductName(String orderNo) {
        List<OrderItem> items = orderItemMapper.selectByOrderNo(orderNo);
        if (items == null || items.isEmpty()) {
            return "商品";
        }
        String name = items.get(0).getProductName();
        if (items.size() > 1) {
            name = name + "等" + items.size() + "件商品";
        }
        return name;
    }

    /**
     * 发送实物订单发货通知（提取订单信息后调用通知服务）
     */
    private void sendOrderShippingNotification(OrderInfo order) {
        String orderNo = order.getOrderNo();
        String productName = getOrderProductName(orderNo);

        // 支付金额
        String payAmount = "";
        if (order.getTotalAmount() != null) {
            payAmount = order.getTotalAmount().stripTrailingZeros().toPlainString() + "元";
        }

        // 收货信息（从receiverInfo JSON中提取姓名+手机+地址摘要）
        String receiverInfo = "";
        if (StrUtil.isNotBlank(order.getReceiverInfo())) {
            try {
                JSONObject json = JSONUtil.parseObj(order.getReceiverInfo());
                String name = json.getStr("name", "");
                String phone = json.getStr("phone", "");
                String address = json.getStr("address", "");
                // 手机号脱敏
                if (phone.length() >= 7) {
                    phone = phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
                }
                receiverInfo = name + " " + phone;
                if (StrUtil.isNotBlank(address) && receiverInfo.length() + address.length() <= 20) {
                    receiverInfo = receiverInfo + " " + address;
                }
            } catch (Exception e) {
                log.warn("解析收货信息失败: {}", e.getMessage());
            }
        }

        // 店铺名称（查询卖家信息）
        String shopName = "";
        if (order.getSellerId() != null) {
            User seller = userMapper.selectById(order.getSellerId());
            if (seller != null && StrUtil.isNotBlank(seller.getNickname())) {
                shopName = seller.getNickname();
            }
        }

        pushNotificationService.sendShippingNotification(
                order.getUserId(), orderNo, productName, payAmount, receiverInfo, shopName);
    }

    /**
     * 根据套餐图标文件ID解析出访问URL
     */
    private String resolvePackageIconUrl(Long iconDocId) {
        if (iconDocId == null || sysDocService == null) {
            return null;
        }
        try {
            SysDoc doc = sysDocService.getById(iconDocId);
            if (doc != null) {
                return sysDocService.resolveAccessUrl(doc);
            }
        } catch (Exception e) {
            log.warn("解析套餐图标URL失败, iconDocId={}: {}", iconDocId, e.getMessage());
        }
        return null;
    }
}
