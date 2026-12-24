package com.example.ht.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.example.ht.dto.*;
import com.example.ht.product.entity.Product;
import com.example.ht.exception.BusinessException;
import com.example.ht.product.entity.ShoppingCart;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.mapper.ShoppingCartMapper;
import com.example.ht.service.CouponConstraintService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 优惠券约束验证服务实现类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CouponConstraintServiceImpl implements CouponConstraintService {

    private final ShoppingCartMapper shoppingCartMapper;
    private final ProductMapper productMapper;
    
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public CouponConstraintResultDTO validateCouponConstraints(Long userId, Long couponId, List<Long> cartItemIds) {
        log.info("验证用户{}使用优惠券{}的约束，购物车项:{}", userId, couponId, cartItemIds);
        
        try {
            CouponConstraintResultDTO result = new CouponConstraintResultDTO();
            result.setCouponId(couponId);
            result.setCouponName("测试优惠券"); // 模拟数据
            result.setConstraintChecks(new ArrayList<>());
            result.setTips(new ArrayList<>());
            result.setWarnings(new ArrayList<>());
            
            // 获取购物车项
            List<ShoppingCart> cartItems = getCartItems(userId, cartItemIds);
            if (CollUtil.isEmpty(cartItems)) {
                result.setCanUse(false);
                result.setMainReason("购物车为空");
                return result;
            }
            
            // 计算购物车总金额
            BigDecimal totalAmount = calculateCartAmount(cartItems);
            result.setCurrentAmount(totalAmount);
            
            // 模拟各种约束检查
            List<CouponConstraintResultDTO.ConstraintCheckDTO> checks = new ArrayList<>();
            
            // 1. 金额门槛检查
            BigDecimal minAmount = new BigDecimal("100"); // 模拟最低100元
            CouponConstraintResultDTO.ConstraintCheckDTO amountCheck = new CouponConstraintResultDTO.ConstraintCheckDTO();
            amountCheck.setConstraintType(1);
            amountCheck.setConstraintName("金额门槛");
            amountCheck.setPassed(totalAmount.compareTo(minAmount) >= 0);
            amountCheck.setDescription(String.format("需满%s元，当前%s元", minAmount, totalAmount));
            if (!amountCheck.getPassed()) {
                BigDecimal shortfall = minAmount.subtract(totalAmount);
                amountCheck.setSuggestion(String.format("还需购买%s元商品", shortfall));
                result.setShortfallAmount(shortfall);
            }
            result.setRequiredMinAmount(minAmount);
            checks.add(amountCheck);
            
            // 2. 商品范围检查
            CouponConstraintResultDTO.ConstraintCheckDTO productCheck = new CouponConstraintResultDTO.ConstraintCheckDTO();
            productCheck.setConstraintType(2);
            productCheck.setConstraintName("商品范围");
            productCheck.setPassed(true); // 模拟通过
            productCheck.setDescription("适用于所有商品");
            checks.add(productCheck);
            
            // 3. 有效期检查
            CouponConstraintResultDTO.ConstraintCheckDTO timeCheck = new CouponConstraintResultDTO.ConstraintCheckDTO();
            timeCheck.setConstraintType(3);
            timeCheck.setConstraintName("有效期");
            timeCheck.setPassed(true);
            timeCheck.setDescription("优惠券在有效期内");
            checks.add(timeCheck);
            
            // 4. 使用次数检查
            CouponConstraintResultDTO.ConstraintCheckDTO usageCheck = new CouponConstraintResultDTO.ConstraintCheckDTO();
            usageCheck.setConstraintType(4);
            usageCheck.setConstraintName("使用次数");
            usageCheck.setPassed(true);
            usageCheck.setDescription("未超过使用次数限制");
            checks.add(usageCheck);
            
            result.setConstraintChecks(checks);
            
            // 判断整体是否可用
            boolean canUse = checks.stream().allMatch(CouponConstraintResultDTO.ConstraintCheckDTO::getPassed);
            result.setCanUse(canUse);
            
            if (canUse) {
                result.setExpectedDiscountAmount(new BigDecimal("10")); // 模拟优惠10元
                result.getTips().add("可以使用此优惠券");
            } else {
                result.setMainReason("不满足使用条件");
                result.getTips().add("请查看详细约束检查结果");
            }
            
            // 添加使用提示
            result.getTips().add("此优惠券不可与其他满减券叠加使用");
            result.getTips().add("使用后不可退还，请谨慎选择");
            
            log.info("用户{}优惠券{}约束验证完成：{}", userId, couponId, canUse ? "可用" : "不可用");
            return result;
            
        } catch (Exception e) {
            log.error("验证优惠券约束失败", e);
            throw new BusinessException(500, "验证优惠券约束失败: " + e.getMessage());
        }
    }

    @Override
    public CouponConstraintResultDTO validateUserCouponConstraints(Long userId, Long userCouponId, List<Long> cartItemIds) {
        log.info("验证用户{}的用户优惠券{}约束", userId, userCouponId);
        
        try {
            // 模拟根据用户优惠券ID查找对应的优惠券ID
            Long couponId = 1L; // 模拟数据
            
            CouponConstraintResultDTO result = validateCouponConstraints(userId, couponId, cartItemIds);
            
            // 添加额外的用户优惠券特定检查
            CouponConstraintResultDTO.ConstraintCheckDTO statusCheck = new CouponConstraintResultDTO.ConstraintCheckDTO();
            statusCheck.setConstraintType(5);
            statusCheck.setConstraintName("优惠券状态");
            statusCheck.setPassed(true);
            statusCheck.setDescription("优惠券状态正常，可以使用");
            result.getConstraintChecks().add(statusCheck);
            
            return result;
            
        } catch (Exception e) {
            log.error("验证用户优惠券约束失败", e);
            throw new BusinessException(500, "验证用户优惠券约束失败: " + e.getMessage());
        }
    }

    @Override
    public List<String> getCouponConstraintTips(Long userId, Long productId) {
        log.info("获取用户{}商品{}的优惠券约束提示", userId, productId);
        
        try {
            List<String> tips = new ArrayList<>();
            
            // 获取商品信息
            Product product = productMapper.selectById(productId);
            if (product == null) {
                tips.add("商品不存在");
                return tips;
            }
            
            // 模拟约束提示
            tips.add("此商品支持使用满减优惠券");
            tips.add("部分优惠券可能有品类限制");
            
            if (product.getPriceNum().compareTo(new BigDecimal("100")) >= 0) {
                tips.add("价格满100元，可使用大部分优惠券");
            } else {
                tips.add("价格未满100元，优惠券选择有限");
            }
            
            tips.add("节假日期间优惠券使用规则可能调整");
            
            log.info("用户{}商品{}约束提示获取完成，共{}条", userId, productId, tips.size());
            return tips;
            
        } catch (Exception e) {
            log.error("获取优惠券约束提示失败", e);
            return Arrays.asList("获取约束提示失败");
        }
    }

    @Override
    public List<String> getCouponStackingTips(Long userId, List<Long> couponIds) {
        log.info("获取用户{}优惠券{}叠加规则提示", userId, couponIds);
        
        try {
            List<String> tips = new ArrayList<>();
            
            if (CollUtil.isEmpty(couponIds)) {
                tips.add("请先选择要使用的优惠券");
                return tips;
            }
            
            if (couponIds.size() == 1) {
                tips.add("单独使用优惠券，无叠加限制");
            } else {
                tips.add("多张优惠券叠加使用规则：");
                tips.add("1. 满减券与折扣券不能同时使用");
                tips.add("2. 同类型优惠券只能选择一张");
                tips.add("3. 免邮券可与其他优惠券叠加");
                tips.add("4. 特殊活动券可能有独占限制");
            }
            
            tips.add("系统将自动为您选择最优惠的组合");
            
            log.info("用户{}优惠券叠加提示获取完成", userId);
            return tips;
            
        } catch (Exception e) {
            log.error("获取优惠券叠加提示失败", e);
            return Arrays.asList("获取叠加提示失败");
        }
    }

    @Override
    public CouponConstraintResultDTO checkCouponConflicts(Long userId, List<Long> appliedCouponIds, Long newCouponId) {
        log.info("检查用户{}优惠券冲突，已应用:{}, 新券:{}", userId, appliedCouponIds, newCouponId);
        
        try {
            CouponConstraintResultDTO result = new CouponConstraintResultDTO();
            result.setCouponId(newCouponId);
            result.setCouponName("新优惠券");
            result.setConstraintChecks(new ArrayList<>());
            result.setTips(new ArrayList<>());
            result.setWarnings(new ArrayList<>());
            
            if (CollUtil.isEmpty(appliedCouponIds)) {
                result.setCanUse(true);
                result.getTips().add("无冲突，可以使用");
                return result;
            }
            
            // 模拟冲突检查
            boolean hasConflict = false;
            
            // 检查是否有满减券冲突
            if (appliedCouponIds.contains(1L) && newCouponId.equals(2L)) {
                hasConflict = true;
                result.getWarnings().add("满减券不能与折扣券同时使用");
            }
            
            // 检查是否有重复券
            if (appliedCouponIds.contains(newCouponId)) {
                hasConflict = true;
                result.getWarnings().add("相同优惠券不能重复使用");
            }
            
            result.setCanUse(!hasConflict);
            if (!hasConflict) {
                result.setMainReason("无冲突");
                result.getTips().add("可以与已选优惠券叠加使用");
            } else {
                result.setMainReason("存在冲突");
                result.getTips().add("请调整优惠券选择");
            }
            
            log.info("用户{}优惠券冲突检查完成：{}", userId, hasConflict ? "有冲突" : "无冲突");
            return result;
            
        } catch (Exception e) {
            log.error("检查优惠券冲突失败", e);
            throw new BusinessException(500, "检查优惠券冲突失败: " + e.getMessage());
        }
    }

    @Override
    public List<CouponUsageSuggestionDTO> getCouponUsageSuggestions(Long userId, List<Long> cartItemIds) {
        log.info("获取用户{}购物车{}的优惠券使用建议", userId, cartItemIds);
        
        try {
            List<CouponUsageSuggestionDTO> suggestions = new ArrayList<>();
            
            // 获取购物车信息
            List<ShoppingCart> cartItems = getCartItems(userId, cartItemIds);
            BigDecimal totalAmount = calculateCartAmount(cartItems);
            
            // 建议1：最优组合
            CouponUsageSuggestionDTO optimalSuggestion = new CouponUsageSuggestionDTO();
            optimalSuggestion.setSuggestionType(1);
            optimalSuggestion.setTitle("最优惠组合推荐");
            optimalSuggestion.setContent("为您推荐最节省的优惠券组合");
            optimalSuggestion.setExpectedSavings(new BigDecimal("15"));
            optimalSuggestion.setPriority(1);
            
            optimalSuggestion.setCouponId(1L);
            optimalSuggestion.setCouponName("满100减10元券");
            optimalSuggestion.setExpectedDiscountAmount(new BigDecimal("10"));
            optimalSuggestion.setUsageCondition("满100元可用");
            optimalSuggestion.setRecommended(true);
            optimalSuggestion.setSuggestedActions(Arrays.asList("选择推荐的优惠券", "确认使用"));
            suggestions.add(optimalSuggestion);
            
            // 建议2：增加商品建议
            if (totalAmount.compareTo(new BigDecimal("200")) < 0) {
                CouponUsageSuggestionDTO addProductSuggestion = new CouponUsageSuggestionDTO();
                addProductSuggestion.setSuggestionType(3);
                addProductSuggestion.setTitle("凑单享更大优惠");
                BigDecimal needed = new BigDecimal("200").subtract(totalAmount);
                addProductSuggestion.setContent(String.format("再购买%s元商品，可使用满200减30优惠券", needed));
                addProductSuggestion.setExpectedSavings(new BigDecimal("30"));
                addProductSuggestion.setPriority(2);
                addProductSuggestion.setSuggestedActions(Arrays.asList(
                    "浏览推荐商品", 
                    String.format("添加%s元商品到购物车", needed),
                    "使用满200减30优惠券"
                ));
                suggestions.add(addProductSuggestion);
            }
            
            // 按优先级排序
            suggestions.sort(Comparator.comparing(CouponUsageSuggestionDTO::getPriority));
            
            log.info("用户{}优惠券使用建议获取完成，共{}条", userId, suggestions.size());
            return suggestions;
            
        } catch (Exception e) {
            log.error("获取优惠券使用建议失败", e);
            throw new BusinessException(500, "获取优惠券使用建议失败: " + e.getMessage());
        }
    }

    /**
     * 获取购物车项
     */
    private List<ShoppingCart> getCartItems(Long userId, List<Long> cartItemIds) {
        if (CollUtil.isEmpty(cartItemIds)) {
            // 如果没有指定购物车项，获取所有选中的
            return shoppingCartMapper.selectByUserId(userId).stream()
                .filter(cart -> cart.getSelected() == 1)
                .collect(Collectors.toList());
        } else {
            // 获取指定的购物车项
            return cartItemIds.stream()
                .map(shoppingCartMapper::selectById)
                .filter(Objects::nonNull)
                .filter(cart -> cart.getUserId().equals(userId))
                .collect(Collectors.toList());
        }
    }

    /**
     * 计算购物车总金额
     */
    private BigDecimal calculateCartAmount(List<ShoppingCart> cartItems) {
        if (CollUtil.isEmpty(cartItems)) {
            return BigDecimal.ZERO;
        }
        
        List<Long> productIds = cartItems.stream()
            .map(ShoppingCart::getProductId)
            .distinct()
            .collect(Collectors.toList());
        
        List<Product> products = productMapper.selectBatchIds(productIds);
        Map<Long, Product> productMap = products.stream()
            .collect(Collectors.toMap(Product::getId, p -> p));
        
        return cartItems.stream()
            .filter(cart -> productMap.containsKey(cart.getProductId()))
            .map(cart -> {
                Product product = productMap.get(cart.getProductId());
                return product.getPriceNum().multiply(new BigDecimal(cart.getQuantity()));
            })
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}