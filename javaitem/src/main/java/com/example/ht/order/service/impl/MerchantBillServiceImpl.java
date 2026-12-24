package com.example.ht.order.service.impl;

import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import com.example.ht.dto.MerchantBillCreateDTO;
import com.example.ht.dto.OrderCreateResponseDTO;
import com.example.ht.entity.OrderInfo;
import com.example.ht.entity.OrderItem;
import com.example.ht.entity.UserAddress;
import com.example.ht.enums.OrderStatus;
import com.example.ht.enums.OrderType;
import com.example.ht.enums.PayStatus;
import com.example.ht.exception.BusinessException;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.mapper.OrderItemMapper;
import com.example.ht.mapper.UserAddressMapper;
import com.example.ht.order.service.MerchantBillService;
import com.example.ht.product.entity.Product;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.service.ProductPriceService;
import com.example.ht.shopstat.event.ShopStatProductChangedEvent;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class MerchantBillServiceImpl implements MerchantBillService {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final OrderInfoMapper orderInfoMapper;
    private final OrderItemMapper orderItemMapper;
    private final ProductMapper productMapper;
    private final UserMapper userMapper;
    private final UserAddressMapper userAddressMapper;
    private final ProductPriceService productPriceService;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderCreateResponseDTO create(Long sellerId, MerchantBillCreateDTO dto) {
        if (sellerId == null) {
            throw new BusinessException(401, "未登录");
        }
        if (Boolean.TRUE.equals(dto.getDraft())) {
            throw new BusinessException(400, "草稿请在客户端本地保存，提交时请关闭草稿标记");
        }
        if (dto.getItems() == null || dto.getItems().isEmpty()) {
            throw new BusinessException(400, "请至少选择一件商品");
        }

        String collect = StrUtil.blankToDefault(dto.getCollectStatus(), "UNPAID").toUpperCase();
        if (!"UNPAID".equals(collect) && !"PRIVATE_PAID".equals(collect) && !"DEBT".equals(collect)) {
            throw new BusinessException(400, "收款状态无效");
        }

        Long buyerUserId = dto.getBuyerUserId() != null ? dto.getBuyerUserId() : sellerId;
        boolean isPickup = "pickup".equalsIgnoreCase(dto.getDeliveryType());

        BigDecimal totalAmount = BigDecimal.ZERO;
        List<ResolvedLine> lines = new ArrayList<>();

        for (MerchantBillCreateDTO.Item item : dto.getItems()) {
            if (item.getQuantity() == null || item.getQuantity() <= 0) {
                throw new BusinessException(400, "商品数量无效");
            }

            boolean isTemp = item.getProductId() == null;
            if (isTemp) {
                String tempName = StrUtil.trim(item.getTempName());
                if (StrUtil.isBlank(tempName)) {
                    throw new BusinessException(400, "临时商品名称不能为空");
                }
                if (StrUtil.isBlank(item.getPrice())) {
                    throw new BusinessException(400, "临时商品价格不能为空");
                }
                BigDecimal unitPrice = new BigDecimal(item.getPrice().trim());
                if (unitPrice.compareTo(BigDecimal.ZERO) < 0) {
                    throw new BusinessException(400, "临时商品价格无效");
                }
                ResolvedLine line = new ResolvedLine();
                line.temp = true;
                line.tempName = tempName;
                line.productSpec = item.getProductSpec();
                line.quantity = item.getQuantity();
                line.unitPrice = unitPrice;
                lines.add(line);
                totalAmount = totalAmount.add(unitPrice.multiply(BigDecimal.valueOf(item.getQuantity())));
                continue;
            }

            Product product = productMapper.selectById(item.getProductId());
            if (product == null) {
                throw new BusinessException(400, "商品不存在");
            }
            if (!sellerId.equals(product.getCreateUserId())) {
                throw new BusinessException(403, "只能为自己的商品开单");
            }
            if (product.getStatus() != null && product.getStatus() != 1) {
                throw new BusinessException(400, "商品已下架: " + resolveProductName(product));
            }
            if (product.getInventory() != null && product.getInventory() < item.getQuantity()) {
                throw new BusinessException(400, "库存不足: " + resolveProductName(product));
            }

            BigDecimal unitPrice;
            if (StrUtil.isNotBlank(item.getPrice())) {
                unitPrice = new BigDecimal(item.getPrice().trim());
            } else {
                Long priceUserId = dto.getBuyerUserId() != null ? dto.getBuyerUserId() : sellerId;
                unitPrice = productPriceService.resolvePurchasePrice(product, priceUserId, item.getProductSpec());
            }
            if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) < 0) {
                throw new BusinessException(400, "商品价格无效");
            }
            ResolvedLine line = new ResolvedLine();
            line.temp = false;
            line.product = product;
            line.productSpec = item.getProductSpec();
            line.quantity = item.getQuantity();
            line.unitPrice = unitPrice;
            lines.add(line);
            totalAmount = totalAmount.add(unitPrice.multiply(BigDecimal.valueOf(item.getQuantity())));
        }

        ResolvedLine first = lines.get(0);
        String orderNo = "MB" + System.currentTimeMillis() + RandomUtil.randomInt(1000, 9999);
        OrderInfo order = new OrderInfo();
        order.setOrderNo(orderNo);
        order.setOrderType(OrderType.PRODUCT.getCode());
        order.setUserId(buyerUserId);
        order.setSellerId(sellerId);
        if (!first.temp && first.product != null) {
            order.setProductId(first.product.getId());
            order.setProductName(resolveProductName(first.product));
            order.setProductImage(firstImage(first.product));
        } else {
            // 纯临时单：头表用 0 占位，避免 product_id NOT NULL 约束失败
            order.setProductId(0L);
            order.setProductName(first.tempName);
            order.setProductImage(null);
        }
        order.setProductSpec(first.productSpec);
        order.setQuantity(first.quantity);
        order.setUnitPrice(first.unitPrice);
        order.setShippingFee(BigDecimal.ZERO);
        order.setTotalAmount(totalAmount);
        order.setDeliveryType(isPickup ? "pickup" : "express");
        order.setAddressId(dto.getAddressId());
        order.setPickupPointId(dto.getPickupPointId());
        order.setPickupContactName(dto.getPickupContactName());
        order.setPickupContactPhone(dto.getPickupContactPhone());

        String remark = StrUtil.nullToEmpty(dto.getBuyerRemark());
        if ("DEBT".equals(collect)) {
            remark = (remark.isEmpty() ? "" : remark + " | ") + "[已欠款]";
        } else if ("PRIVATE_PAID".equals(collect)) {
            remark = (remark.isEmpty() ? "" : remark + " | ") + "[已私下收款]";
        }
        if (StrUtil.isNotBlank(dto.getSenderName()) || StrUtil.isNotBlank(dto.getSenderPhone())) {
            remark = (remark.isEmpty() ? "" : remark + " | ")
                    + "[发货人:" + StrUtil.nullToEmpty(dto.getSenderName()) + " "
                    + StrUtil.nullToEmpty(dto.getSenderPhone()) + "]";
        }
        order.setRemark(remark);

        if ("PRIVATE_PAID".equals(collect)) {
            order.setOrderStatus(OrderStatus.PENDING_SHIPMENT.getCode());
            order.setPayStatus(PayStatus.PAY_SUCCESS.getCode());
            order.setPayMethod("OFFLINE");
            order.setPayTime(LocalDateTime.now());
        } else {
            order.setOrderStatus(OrderStatus.WAIT_PAY.getCode());
            order.setPayStatus(PayStatus.WAIT_PAY.getCode());
        }

        order.setReceiverInfo(buildReceiverInfo(sellerId, buyerUserId, dto, isPickup));
        order.setCreateTime(LocalDateTime.now());
        order.setUpdateTime(LocalDateTime.now());
        order.setDeleted(0);
        orderInfoMapper.insert(order);

        User seller = userMapper.selectById(sellerId);
        for (ResolvedLine line : lines) {
            OrderItem oi = new OrderItem();
            oi.setOrderNo(orderNo);
            oi.setQuantity(line.quantity);
            oi.setUnitPrice(line.unitPrice);
            oi.setTotalAmount(line.unitPrice.multiply(BigDecimal.valueOf(line.quantity)));
            oi.setProductSpec(line.productSpec);
            oi.setSellerId(sellerId);
            if (seller != null) {
                oi.setSellerNickname(seller.getNickname());
                oi.setSellerAvatar(seller.getAvatarUrl());
            }
            oi.setCreateTime(LocalDateTime.now());

            if (line.temp) {
                oi.setProductId(0L);
                oi.setProductName(line.tempName);
                oi.setProductDesc("[临时商品]");
            } else {
                Product product = line.product;
                if (product.getInventory() != null) {
                    int deduct = productMapper.deductInventory(product.getId(), line.quantity);
                    if (deduct <= 0) {
                        throw new BusinessException(400, "库存不足: " + resolveProductName(product));
                    }
                }
                eventPublisher.publishEvent(new ShopStatProductChangedEvent(
                        product.getCreateUserId(), product.getId(), 0L, 0L,
                        Integer.valueOf(1).equals(product.getStatus())));
                oi.setProductId(product.getId());
                oi.setProductName(resolveProductName(product));
                oi.setProductImage(firstImage(product));
                oi.setProductDesc(product.getDescription());
                oi.setOriginalPrice(product.getPriceNum());
            }
            orderItemMapper.insert(oi);
        }

        OrderCreateResponseDTO response = new OrderCreateResponseDTO();
        response.setOrderNo(orderNo);
        response.setPayAmount(order.getTotalAmount().toPlainString());
        response.setStatus("PRIVATE_PAID".equals(collect) ? "PAID" : "CREATED");
        response.setCreateTime(order.getCreateTime().format(FORMATTER));
        log.info("商家{}为客户{}开单成功 orderNo={} collect={} lines={}", sellerId, buyerUserId, orderNo, collect, lines.size());
        return response;
    }

    private String buildReceiverInfo(Long sellerId, Long buyerUserId, MerchantBillCreateDTO dto, boolean isPickup) {
        try {
            Map<String, Object> rec = new LinkedHashMap<>();
            if (isPickup) {
                rec.put("pickup", true);
                rec.put("name", dto.getPickupContactName());
                rec.put("phone", dto.getPickupContactPhone());
                return JSON.writeValueAsString(rec);
            }
            if (dto.getAddressId() != null) {
                UserAddress addr = userAddressMapper.selectById(dto.getAddressId());
                if (addr != null && (buyerUserId.equals(addr.getUserId()) || sellerId.equals(addr.getUserId()))) {
                    rec.put("name", addr.getName());
                    rec.put("phone", addr.getPhone());
                    rec.put("province", addr.getProvince());
                    rec.put("city", addr.getCity());
                    rec.put("area", addr.getArea());
                    rec.put("address", addr.getAddress());
                    return JSON.writeValueAsString(rec);
                }
            }
            if (StrUtil.isBlank(dto.getReceiverName()) || StrUtil.isBlank(dto.getReceiverPhone())) {
                throw new BusinessException(400, "请填写收货人姓名和手机号");
            }
            rec.put("name", dto.getReceiverName());
            rec.put("phone", dto.getReceiverPhone());
            rec.put("province", dto.getReceiverProvince());
            rec.put("city", dto.getReceiverCity());
            rec.put("area", dto.getReceiverArea());
            rec.put("address", dto.getReceiverAddress());
            return JSON.writeValueAsString(rec);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(500, "收货信息写入失败");
        }
    }

    private static String resolveProductName(Product product) {
        if (product == null) {
            return "未命名商品";
        }
        if (StrUtil.isNotBlank(product.getName())) {
            return product.getName();
        }
        if (StrUtil.isNotBlank(product.getDescription())) {
            return product.getDescription();
        }
        return "未命名商品";
    }

    private static String firstImage(Product product) {
        if (product == null || StrUtil.isBlank(product.getImageList())) {
            return null;
        }
        String raw = product.getImageList().trim();
        try {
            if (raw.startsWith("[")) {
                com.fasterxml.jackson.databind.JsonNode arr = JSON.readTree(raw);
                if (arr.isArray() && arr.size() > 0) {
                    String first = arr.get(0).asText();
                    return StrUtil.isNotBlank(first) ? first.trim() : null;
                }
                return null;
            }
        } catch (Exception ignored) {
            // fall through to comma split
        }
        String[] parts = raw.split(",");
        return parts.length > 0 ? parts[0].trim().replace("\"", "") : null;
    }

    private static class ResolvedLine {
        boolean temp;
        Product product;
        String tempName;
        String productSpec;
        Integer quantity;
        BigDecimal unitPrice;
    }
}
