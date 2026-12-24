package com.example.ht.product.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.collection.ListUtil;
import com.example.ht.exception.BusinessException;
import com.example.ht.product.dto.CartPriceSnapshotDTO;
import com.example.ht.product.dto.CartTotalPriceDTO;
import com.example.ht.product.dto.CouponApplicationResultDTO;
import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ProductSpec;
import com.example.ht.product.entity.ShoppingCart;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.mapper.ProductSpecMapper;
import com.example.ht.product.mapper.ShoppingCartMapper;
import com.example.ht.product.service.CartPriceSnapshotService;
import com.example.ht.product.service.ProductPriceService;
import com.example.ht.product.util.CartPriceUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 购物车价格快照服务实现类
 *
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CartPriceSnapshotServiceImpl implements CartPriceSnapshotService {

    private final ShoppingCartMapper shoppingCartMapper;
    private final ProductMapper productMapper;
    private final ProductSpecMapper productSpecMapper;
    private final ProductPriceService productPriceService;

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final BigDecimal BULK_DISCOUNT_THRESHOLD = BigDecimal.valueOf(5);
    private static final BigDecimal BULK_DISCOUNT_RATE = new BigDecimal("0.9");
    private static final BigDecimal COUPON_MIN_AMOUNT = new BigDecimal("100");
    private static final BigDecimal COUPON_DISCOUNT_AMOUNT = BigDecimal.TEN;

    @Override
    public List<CartPriceSnapshotDTO> getCartPriceSnapshot(Long userId) {
        log.info("获取用户{}的购物车价格快照", userId);

        try {
            List<ShoppingCart> cartList = shoppingCartMapper.selectByUserId(userId);
            if (CollUtil.isEmpty(cartList)) {
                return new ArrayList<>();
            }

            List<Long> productIds = cartList.stream()
                    .map(ShoppingCart::getProductId)
                    .distinct()
                    .collect(Collectors.toList());

            List<Product> products = productMapper.selectBatchIds(productIds);
            productPriceService.calculateDisplayPrices(products, userId);
            Map<Long, Product> productMap = products.stream()
                    .collect(Collectors.toMap(Product::getId, p -> p));

            Map<Long, List<ProductSpec>> specsByProductId = productSpecMapper.selectByProductIds(productIds).stream()
                    .collect(Collectors.groupingBy(ProductSpec::getProductId));

            return cartList.stream()
                    .map(cart -> buildPriceSnapshot(
                            cart,
                            productMap.get(cart.getProductId()),
                            userId,
                            specsByProductId.getOrDefault(cart.getProductId(), Collections.emptyList())
                    ))
                    .collect(Collectors.toList());

        } catch (Exception e) {
            log.error("获取购物车价格快照失败", e);
            throw new BusinessException(500,"获取价格快照失败: " + e.getMessage());
        }
    }

    @Override
    public List<CartPriceSnapshotDTO> getCartItemsPriceSnapshot(Long userId, List<Long> cartItemIds) {
        log.info("获取用户{}指定购物车项{}的价格快照", userId, cartItemIds);

        try {
            if (CollUtil.isEmpty(cartItemIds)) {
                return new ArrayList<>();
            }

            // 获取指定购物车项
            List<ShoppingCart> cartItems = cartItemIds.stream()
                    .map(shoppingCartMapper::selectById)
                    .filter(Objects::nonNull)
                    .filter(cart -> cart.getUserId().equals(userId))
                    .collect(Collectors.toList());

            if (CollUtil.isEmpty(cartItems)) {
                return new ArrayList<>();
            }

            // 获取商品信息
            List<Long> productIds = cartItems.stream()
                    .map(ShoppingCart::getProductId)
                    .distinct()
                    .collect(Collectors.toList());

            List<Product> products = productMapper.selectBatchIds(productIds);
            productPriceService.calculateDisplayPrices(products, userId);
            Map<Long, Product> productMap = products.stream()
                    .collect(Collectors.toMap(Product::getId, p -> p));

            Map<Long, List<ProductSpec>> specsByProductId = productSpecMapper.selectByProductIds(productIds).stream()
                    .collect(Collectors.groupingBy(ProductSpec::getProductId));

            // 构建价格快照
            return cartItems.stream()
                    .map(cart -> buildPriceSnapshot(
                            cart,
                            productMap.get(cart.getProductId()),
                            userId,
                            specsByProductId.getOrDefault(cart.getProductId(), Collections.emptyList())
                    ))
                    .collect(Collectors.toList());

        } catch (Exception e) {
            log.error("获取指定购物车项价格快照失败", e);
            throw new BusinessException(500, "获取价格快照失败: " + e.getMessage());
        }
    }

    @Override
    public CartPriceSnapshotDTO calculateProductPrice(Long userId, Long productId, Integer quantity, String productSpec) {
        log.info("计算商品{}价格信息，用户:{}, 数量:{}", productId, userId, quantity);

        try {
            // 获取商品信息
            Product product = productMapper.selectById(productId);
            if (product == null) {
                throw new BusinessException(30001, "商品不存在");
            }

            // 创建临时购物车项用于计算
            ShoppingCart tempCart = new ShoppingCart();
            tempCart.setProductId(productId);
            tempCart.setProductSpec(productSpec);
            tempCart.setQuantity(quantity);
            tempCart.setSelected(1);

            productPriceService.calculateDisplayPrices(ListUtil.of(product), userId);
            List<ProductSpec> productSpecs = productSpecMapper.selectByProductId(productId);
            return buildPriceSnapshot(tempCart, product, userId, productSpecs);

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("计算商品价格失败", e);
            throw new BusinessException(500, "计算价格失败: " + e.getMessage());
        }
    }

    @Override
    public List<CartPriceSnapshotDTO> checkPriceChanges(Long userId) {
        log.info("检查用户{}购物车价格变动", userId);

        try {
            List<CartPriceSnapshotDTO> currentSnapshots = getCartPriceSnapshot(userId);
            List<CartPriceSnapshotDTO> changedItems = new ArrayList<>();

            for (CartPriceSnapshotDTO snapshot : currentSnapshots) {
                if (CollUtil.isNotEmpty(snapshot.getPriceChangeNotices())) {
                    changedItems.add(snapshot);
                }
            }

            log.info("用户{}购物车有{}项商品发生价格变动", userId, changedItems.size());
            return changedItems;

        } catch (Exception e) {
            log.error("检查价格变动失败", e);
            throw new BusinessException(500, "检查价格变动失败: " + e.getMessage());
        }
    }

    @Override
    public CartTotalPriceDTO getCartTotalPrice(Long userId, Boolean selectedOnly) {
        log.info("计算用户{}购物车总价，仅选中商品:{}", userId, selectedOnly);

        try {
            List<CartPriceSnapshotDTO> snapshots = getCartPriceSnapshot(userId);

            if (selectedOnly != null && selectedOnly) {
                snapshots = snapshots.stream()
                        .filter(CartPriceSnapshotDTO::getSelected)
                        .collect(Collectors.toList());
            }

            CartTotalPriceDTO totalPrice = new CartTotalPriceDTO();
            totalPrice.setTotalQuantity(0);
            totalPrice.setOriginalTotalAmount(BigDecimal.ZERO);
            totalPrice.setPromotionDiscountAmount(BigDecimal.ZERO);
            totalPrice.setCouponDiscountAmount(BigDecimal.ZERO);
            totalPrice.setFinalTotalAmount(BigDecimal.ZERO);
            totalPrice.setTotalSavedAmount(BigDecimal.ZERO);
            totalPrice.setAppliedPromotions(new ArrayList<>());
            totalPrice.setAppliedCoupons(new ArrayList<>());
            totalPrice.setAvailableCoupons(new ArrayList<>());
            totalPrice.setPriceNotices(new ArrayList<>());
            totalPrice.setHasPriceChanges(false);
            totalPrice.setHasStockIssues(false);
            totalPrice.setStockIssues(new ArrayList<>());

            if (CollUtil.isEmpty(snapshots)) {
                return totalPrice;
            }

            // 计算总价信息
            for (CartPriceSnapshotDTO snapshot : snapshots) {
                totalPrice.setTotalQuantity(totalPrice.getTotalQuantity() + snapshot.getQuantity());
                totalPrice.setOriginalTotalAmount(
                        totalPrice.getOriginalTotalAmount().add(
                                snapshot.getOriginalPrice().multiply(new BigDecimal(snapshot.getQuantity()))
                        )
                );
                totalPrice.setFinalTotalAmount(totalPrice.getFinalTotalAmount().add(snapshot.getSubtotal()));
                totalPrice.setTotalSavedAmount(totalPrice.getTotalSavedAmount().add(snapshot.getSavedAmount()));

                // 检查价格变动和库存问题
                if (CollUtil.isNotEmpty(snapshot.getPriceChangeNotices())) {
                    totalPrice.setHasPriceChanges(true);
                }

                if (snapshot.getStockStatus() != null && snapshot.getStockStatus() == 0) {
                    totalPrice.setHasStockIssues(true);
                    CartTotalPriceDTO.StockIssueDTO stockIssue = new CartTotalPriceDTO.StockIssueDTO();
                    stockIssue.setProductId(snapshot.getProductId());
                    stockIssue.setProductName(snapshot.getProductName());
                    stockIssue.setCartQuantity(snapshot.getQuantity());
                    stockIssue.setAvailableStock(snapshot.getStockQuantity());
                    stockIssue.setShortageQuantity(snapshot.getQuantity() - snapshot.getStockQuantity());
                    totalPrice.getStockIssues().add(stockIssue);
                }
            }

            // 计算促销和优惠券优惠
            totalPrice.setPromotionDiscountAmount(
                    totalPrice.getOriginalTotalAmount().subtract(totalPrice.getFinalTotalAmount())
            );

            log.info("用户{}购物车总价计算完成：原价{}，最终价格{}",
                    userId, totalPrice.getOriginalTotalAmount(), totalPrice.getFinalTotalAmount());

            return totalPrice;

        } catch (Exception e) {
            log.error("计算购物车总价失败", e);
            throw new BusinessException(500, "计算总价失败: " + e.getMessage());
        }
    }

    @Override
    public CouponApplicationResultDTO applyCouponToCart(Long userId, Long userCouponId, List<Long> cartItemIds) {
        log.info("用户{}应用优惠券{}到购物车", userId, userCouponId);

        try {
            CouponApplicationResultDTO result = new CouponApplicationResultDTO();
            result.setSuccess(false);

            // 这里是模拟实现，实际需要查询优惠券信息并计算优惠
            result.setUserCouponId(userCouponId);
            result.setCouponName("模拟优惠券");
            result.setDiscountAmount(BigDecimal.TEN);
            result.setSuccess(true);
            result.setAppliedItems(cartItemIds != null ? cartItemIds : new ArrayList<>());
            result.setDiscountDetails(new ArrayList<>());

            log.info("用户{}优惠券应用成功", userId);
            return result;

        } catch (Exception e) {
            log.error("应用优惠券失败", e);
            CouponApplicationResultDTO result = new CouponApplicationResultDTO();
            result.setSuccess(false);
            result.setErrorMessage("应用优惠券失败: " + e.getMessage());
            return result;
        }
    }

    @Override
    public boolean removeCouponFromCart(Long userId, Long userCouponId) {
        log.info("用户{}移除购物车中的优惠券{}", userId, userCouponId);

        try {
            // 这里是模拟实现，实际需要移除优惠券的应用
            log.info("用户{}优惠券移除成功", userId);
            return true;

        } catch (Exception e) {
            log.error("移除优惠券失败", e);
            return false;
        }
    }

    /**
     * 构建单个购物车项的价格快照
     */
    private CartPriceSnapshotDTO buildPriceSnapshot(ShoppingCart cart, Product product, Long userId, List<ProductSpec> productSpecs) {
        CartPriceSnapshotDTO snapshot = new CartPriceSnapshotDTO();

        if (product == null) {
            return buildInvalidProductSnapshot(cart);
        }

        boolean hasSpec = productSpecs != null && !productSpecs.isEmpty();
        ProductSpec matchedSpec = CartPriceUtils.matchCartSpec(productSpecs, cart.getProductSpec());
        String priceKey = CartPriceUtils.getActivePriceKey(product.getDisplayPriceLabel());
        BigDecimal unitPrice = CartPriceUtils.resolveUnitPrice(product, matchedSpec, priceKey);
        Integer stockQuantity = CartPriceUtils.resolveStock(product, matchedSpec, hasSpec);

        // 基本信息
        setBasicInfo(snapshot, cart, product, unitPrice);

        // 计算价格信息
        calculatePrices(snapshot, cart, unitPrice);

        // 库存信息
        setStockInfo(snapshot, cart, stockQuantity);

        // 促销和优惠券信息
        setPromotionAndCouponInfo(snapshot, cart, product, userId);

        return snapshot;
    }

    private CartPriceSnapshotDTO buildInvalidProductSnapshot(ShoppingCart cart) {
        CartPriceSnapshotDTO snapshot = new CartPriceSnapshotDTO();
        snapshot.setCartItemId(cart.getId());
        snapshot.setProductId(cart.getProductId());
        snapshot.setProductName("商品已下架");
        snapshot.setProductSpec(cart.getProductSpec());
        snapshot.setQuantity(cart.getQuantity());
        snapshot.setOriginalPrice(BigDecimal.ZERO);
        snapshot.setFinalPrice(BigDecimal.ZERO);
        snapshot.setSubtotal(BigDecimal.ZERO);
        snapshot.setSavedAmount(BigDecimal.ZERO);
        snapshot.setStockStatus(0);
        snapshot.setStockQuantity(0);
        snapshot.setSelected(cart.getSelected() == 1);
        snapshot.setAppliedPromotions(new ArrayList<>());
        snapshot.setAvailableCoupons(new ArrayList<>());

        List<CartPriceSnapshotDTO.PriceChangeNoticeDTO> notices = new ArrayList<>();
        CartPriceSnapshotDTO.PriceChangeNoticeDTO notice = new CartPriceSnapshotDTO.PriceChangeNoticeDTO();
        notice.setNoticeType(3);
        notice.setMessage("商品已下架或不存在");
        notice.setSeverity(3);
        notices.add(notice);
        snapshot.setPriceChangeNotices(notices);

        return snapshot;
    }

    private void setBasicInfo(CartPriceSnapshotDTO snapshot, ShoppingCart cart, Product product, BigDecimal unitPrice) {
        snapshot.setCartItemId(cart.getId());
        snapshot.setProductId(product.getId());
        snapshot.setProductName(product.getName());
        snapshot.setProductSpec(cart.getProductSpec());
        snapshot.setQuantity(cart.getQuantity());
        snapshot.setOriginalPrice(unitPrice);
        snapshot.setSelected(cart.getSelected() == 1);
    }

    private void calculatePrices(CartPriceSnapshotDTO snapshot, ShoppingCart cart, BigDecimal unitPrice) {
        BigDecimal currentPrice = unitPrice == null ? BigDecimal.ZERO : unitPrice;
        BigDecimal promotionPrice = calculatePromotionPrice(currentPrice, cart.getQuantity());
        BigDecimal finalPrice = promotionPrice != null ? promotionPrice : currentPrice;

        snapshot.setPromotionPrice(promotionPrice);
        snapshot.setFinalPrice(finalPrice);
        snapshot.setSubtotal(finalPrice.multiply(BigDecimal.valueOf(cart.getQuantity())));

        BigDecimal originalAmount = currentPrice.multiply(BigDecimal.valueOf(cart.getQuantity()));
        BigDecimal savedAmount = originalAmount.subtract(snapshot.getSubtotal());
        snapshot.setSavedAmount(savedAmount.compareTo(BigDecimal.ZERO) > 0 ? savedAmount : BigDecimal.ZERO);
    }

    private void setStockInfo(CartPriceSnapshotDTO snapshot, ShoppingCart cart, Integer inventory) {
        int stock = inventory == null ? 0 : inventory;
        if (stock <= 0 || stock < cart.getQuantity()) {
            snapshot.setStockStatus(0);
        } else if (stock <= 10) {
            snapshot.setStockStatus(2);
        } else {
            snapshot.setStockStatus(1);
        }
        snapshot.setStockQuantity(stock);
    }

    private void setPromotionAndCouponInfo(CartPriceSnapshotDTO snapshot, ShoppingCart cart, Product product, Long userId) {
        snapshot.setAppliedPromotions(getAppliedPromotions(product, cart.getQuantity()));
        snapshot.setAvailableCoupons(getAvailableCoupons(userId, product));
        snapshot.setPriceChangeNotices(getPriceChangeNotices(product, cart));
    }

    /**
     * 计算促销价格
     */
    private BigDecimal calculatePromotionPrice(BigDecimal currentPrice, Integer quantity) {
        if (BigDecimal.valueOf(quantity).compareTo(BULK_DISCOUNT_THRESHOLD) >= 0) {
            return currentPrice.multiply(BULK_DISCOUNT_RATE)
                    .setScale(2, RoundingMode.HALF_UP);
        }
        return null;
    }

    /**
     * 获取应用的促销活动
     */
    private List<CartPriceSnapshotDTO.PromotionInfoDTO> getAppliedPromotions(Product product, Integer quantity) {
        List<CartPriceSnapshotDTO.PromotionInfoDTO> promotions = new ArrayList<>();

        // 模拟促销活动
        if (quantity >= 5) {
            CartPriceSnapshotDTO.PromotionInfoDTO promotion = new CartPriceSnapshotDTO.PromotionInfoDTO();
            promotion.setPromotionId(1L);
            promotion.setPromotionName("批量优惠");
            promotion.setPromotionType(2);
            promotion.setDiscountAmount(product.getPriceNum().multiply(new BigDecimal("0.1")));
            promotion.setDescription("购买5件以上享9折优惠");
            promotion.setStackable(true);
            promotions.add(promotion);
        }

        return promotions;
    }

    /**
     * 获取可用优惠券
     */
    private List<CartPriceSnapshotDTO.CouponInfoDTO> getAvailableCoupons(Long userId, Product product) {
        List<CartPriceSnapshotDTO.CouponInfoDTO> coupons = new ArrayList<>();

        // 模拟可用优惠券
        CartPriceSnapshotDTO.CouponInfoDTO coupon = new CartPriceSnapshotDTO.CouponInfoDTO();
        coupon.setCouponId(1L);
        coupon.setUserCouponId(1L);
        coupon.setCouponName("满100减10优惠券");
        coupon.setCouponType(1);
        coupon.setDiscountAmount(new BigDecimal("10"));
        coupon.setMinAmount(new BigDecimal("100"));
        coupon.setAvailable(product.getPriceNum().compareTo(new BigDecimal("100")) >= 0);
        coupon.setUnavailableReason(coupon.getAvailable() ? null : "不满足使用条件");
        coupon.setExpireTime(LocalDateTime.now().plusDays(7).format(FORMATTER));
        coupons.add(coupon);

        return coupons;
    }

    /**
     * 获取价格变动提示
     */
    private List<CartPriceSnapshotDTO.PriceChangeNoticeDTO> getPriceChangeNotices(Product product, ShoppingCart cart) {
        List<CartPriceSnapshotDTO.PriceChangeNoticeDTO> notices = new ArrayList<>();

        // 检查库存不足
        if (product.getInventory() != null && product.getInventory() < cart.getQuantity()) {
            CartPriceSnapshotDTO.PriceChangeNoticeDTO notice = new CartPriceSnapshotDTO.PriceChangeNoticeDTO();
            notice.setNoticeType(5);
            notice.setMessage(String.format("库存不足，仅剩%d件", product.getInventory()));
            notice.setSeverity(3);
            notices.add(notice);
        }

        // 检查商品状态
        if (product.getStatus() != 1) {
            CartPriceSnapshotDTO.PriceChangeNoticeDTO notice = new CartPriceSnapshotDTO.PriceChangeNoticeDTO();
            notice.setNoticeType(3);
            notice.setMessage("商品已下架");
            notice.setSeverity(3);
            notices.add(notice);
        }

        return notices;
    }
}
