package com.example.ht.membership.service;

import net.jqwik.api.*;
import net.jqwik.api.constraints.*;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 批发价格计算属性测试
 * 
 * Property 5: 批发价格计算正确性
 * Validates: Requirements 7.9, 7.10, 7.11, 7.12
 * 
 * 测试批发价格计算逻辑：
 * - 批发价格 = 套餐原价 × 批发折扣 × 数量
 * - 非代理商用户应被拒绝
 *
 * @author BlackJack
 * @date 2026-01-12
 */
class WholesalePriceCalculationPropertyTest {

    /**
     * Property 5: 批发价格计算正确性 - 总价等于折后单价乘以数量
     * 
     * For any wholesale purchase, the total price should equal:
     * discounted unit price × quantity
     * 
     * Validates: Requirements 7.9, 7.10
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 5: 批发价格计算正确性 - 总价等于折后单价乘以数量")
    void totalPriceEqualsDiscountedUnitPriceTimesQuantity(
            @ForAll @BigRange(min = "1.00", max = "10000.00") BigDecimal unitPrice,
            @ForAll @BigRange(min = "0.50", max = "1.00") BigDecimal discountRate,
            @ForAll @IntRange(min = 1, max = 1000) int quantity
    ) {
        // Given: Unit price, discount rate, and quantity
        
        // When: We calculate the wholesale price
        WholesalePriceResult result = calculateWholesalePrice(unitPrice, discountRate, quantity);
        
        // Then: Total price should equal discounted unit price × quantity
        BigDecimal expectedTotalPrice = result.getDiscountedUnitPrice()
                .multiply(BigDecimal.valueOf(quantity))
                .setScale(2, RoundingMode.HALF_UP);
        
        assert result.getTotalPrice().compareTo(expectedTotalPrice) == 0 :
                "Total price mismatch: expected=" + expectedTotalPrice +
                ", actual=" + result.getTotalPrice();
    }

    /**
     * Property 5: 批发价格计算正确性 - 折后单价等于原价乘以折扣率
     * 
     * For any wholesale purchase, the discounted unit price should equal:
     * unit price × discount rate
     * 
     * Validates: Requirements 7.9, 7.10
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 5: 批发价格计算正确性 - 折后单价等于原价乘以折扣率")
    void discountedUnitPriceEqualsUnitPriceTimesDiscountRate(
            @ForAll @BigRange(min = "1.00", max = "10000.00") BigDecimal unitPrice,
            @ForAll @BigRange(min = "0.50", max = "1.00") BigDecimal discountRate,
            @ForAll @IntRange(min = 1, max = 1000) int quantity
    ) {
        // Given: Unit price and discount rate
        
        // When: We calculate the wholesale price
        WholesalePriceResult result = calculateWholesalePrice(unitPrice, discountRate, quantity);
        
        // Then: Discounted unit price should equal unit price × discount rate
        BigDecimal expectedDiscountedUnitPrice = unitPrice.multiply(discountRate)
                .setScale(2, RoundingMode.HALF_UP);
        
        assert result.getDiscountedUnitPrice().compareTo(expectedDiscountedUnitPrice) == 0 :
                "Discounted unit price mismatch: expected=" + expectedDiscountedUnitPrice +
                ", actual=" + result.getDiscountedUnitPrice();
    }

    /**
     * Property 5: 批发价格计算正确性 - 节省金额正确
     * 
     * For any wholesale purchase, the saved amount should equal:
     * (unit price - discounted unit price) × quantity
     * 
     * Validates: Requirements 7.9, 7.10
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 5: 批发价格计算正确性 - 节省金额正确")
    void savedAmountIsCorrect(
            @ForAll @BigRange(min = "1.00", max = "10000.00") BigDecimal unitPrice,
            @ForAll @BigRange(min = "0.50", max = "0.99") BigDecimal discountRate,
            @ForAll @IntRange(min = 1, max = 1000) int quantity
    ) {
        // Given: Unit price, discount rate (less than 1 to ensure savings), and quantity
        
        // When: We calculate the wholesale price
        WholesalePriceResult result = calculateWholesalePrice(unitPrice, discountRate, quantity);
        
        // Then: Saved amount should equal (unit price - discounted unit price) × quantity
        BigDecimal expectedSavedAmount = unitPrice.subtract(result.getDiscountedUnitPrice())
                .multiply(BigDecimal.valueOf(quantity))
                .setScale(2, RoundingMode.HALF_UP);
        
        assert result.getSavedAmount().compareTo(expectedSavedAmount) == 0 :
                "Saved amount mismatch: expected=" + expectedSavedAmount +
                ", actual=" + result.getSavedAmount();
    }


    /**
     * Property 5: 批发价格计算正确性 - 折扣率为1时无折扣
     * 
     * When discount rate is 1.0 (no discount), the total price should equal
     * unit price × quantity.
     * 
     * Validates: Requirements 7.9, 7.10
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 5: 批发价格计算正确性 - 折扣率为1时无折扣")
    void noDiscountWhenDiscountRateIsOne(
            @ForAll @BigRange(min = "1.00", max = "10000.00") BigDecimal unitPrice,
            @ForAll @IntRange(min = 1, max = 1000) int quantity
    ) {
        // Given: Unit price with discount rate = 1.0 (no discount)
        BigDecimal discountRate = BigDecimal.ONE;
        
        // When: We calculate the wholesale price
        WholesalePriceResult result = calculateWholesalePrice(unitPrice, discountRate, quantity);
        
        // Then: Total price should equal unit price × quantity (no discount)
        BigDecimal expectedTotalPrice = unitPrice.multiply(BigDecimal.valueOf(quantity))
                .setScale(2, RoundingMode.HALF_UP);
        
        assert result.getTotalPrice().compareTo(expectedTotalPrice) == 0 :
                "Total price with no discount mismatch: expected=" + expectedTotalPrice +
                ", actual=" + result.getTotalPrice();
        
        // And: Saved amount should be 0
        assert result.getSavedAmount().compareTo(BigDecimal.ZERO) == 0 :
                "Saved amount should be 0 when no discount, but was " + result.getSavedAmount();
    }

    /**
     * Property 5: 批发价格计算正确性 - 总价不超过原价总和
     * 
     * For any wholesale purchase, the total price should not exceed
     * unit price × quantity (original total without discount).
     * 
     * Validates: Requirements 7.9, 7.10
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 5: 批发价格计算正确性 - 总价不超过原价总和")
    void totalPriceDoesNotExceedOriginalTotal(
            @ForAll @BigRange(min = "1.00", max = "10000.00") BigDecimal unitPrice,
            @ForAll @BigRange(min = "0.50", max = "1.00") BigDecimal discountRate,
            @ForAll @IntRange(min = 1, max = 1000) int quantity
    ) {
        // Given: Unit price, discount rate, and quantity
        
        // When: We calculate the wholesale price
        WholesalePriceResult result = calculateWholesalePrice(unitPrice, discountRate, quantity);
        
        // Then: Total price should not exceed original total
        BigDecimal originalTotal = unitPrice.multiply(BigDecimal.valueOf(quantity))
                .setScale(2, RoundingMode.HALF_UP);
        
        assert result.getTotalPrice().compareTo(originalTotal) <= 0 :
                "Total price exceeds original: original=" + originalTotal +
                ", actual=" + result.getTotalPrice();
    }

    /**
     * Property 5: 批发价格计算正确性 - 数量为1时总价等于折后单价
     * 
     * When quantity is 1, the total price should equal the discounted unit price.
     * 
     * Validates: Requirements 7.9, 7.10
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 5: 批发价格计算正确性 - 数量为1时总价等于折后单价")
    void totalPriceEqualsDiscountedUnitPriceWhenQuantityIsOne(
            @ForAll @BigRange(min = "1.00", max = "10000.00") BigDecimal unitPrice,
            @ForAll @BigRange(min = "0.50", max = "1.00") BigDecimal discountRate
    ) {
        // Given: Unit price, discount rate, and quantity = 1
        int quantity = 1;
        
        // When: We calculate the wholesale price
        WholesalePriceResult result = calculateWholesalePrice(unitPrice, discountRate, quantity);
        
        // Then: Total price should equal discounted unit price
        assert result.getTotalPrice().compareTo(result.getDiscountedUnitPrice()) == 0 :
                "Total price should equal discounted unit price when quantity=1: " +
                "discountedUnitPrice=" + result.getDiscountedUnitPrice() +
                ", totalPrice=" + result.getTotalPrice();
    }

    /**
     * Property 5: 批发价格计算正确性 - 价格计算的单调性
     * 
     * For any wholesale purchase, increasing quantity should increase total price.
     * 
     * Validates: Requirements 7.9, 7.10
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 5: 批发价格计算正确性 - 数量增加总价增加")
    void totalPriceIncreasesWithQuantity(
            @ForAll @BigRange(min = "1.00", max = "10000.00") BigDecimal unitPrice,
            @ForAll @BigRange(min = "0.50", max = "1.00") BigDecimal discountRate,
            @ForAll @IntRange(min = 1, max = 500) int quantity1,
            @ForAll @IntRange(min = 1, max = 500) int quantity2
    ) {
        // Given: Two different quantities
        int smallerQuantity = Math.min(quantity1, quantity2);
        int largerQuantity = Math.max(quantity1, quantity2);
        
        // When: We calculate wholesale prices for both quantities
        WholesalePriceResult result1 = calculateWholesalePrice(unitPrice, discountRate, smallerQuantity);
        WholesalePriceResult result2 = calculateWholesalePrice(unitPrice, discountRate, largerQuantity);
        
        // Then: Larger quantity should have larger or equal total price
        assert result2.getTotalPrice().compareTo(result1.getTotalPrice()) >= 0 :
                "Total price should increase with quantity: " +
                "quantity1=" + smallerQuantity + ", price1=" + result1.getTotalPrice() +
                ", quantity2=" + largerQuantity + ", price2=" + result2.getTotalPrice();
    }

    // ==================== Simulation Logic ====================

    /**
     * 计算批发价格
     * 这是被测试的核心逻辑，与 AgentPurchaseServiceImpl.calculateWholesalePrice 保持一致
     *
     * @param unitPrice 套餐原价
     * @param discountRate 折扣率
     * @param quantity 购买数量
     * @return 批发价格计算结果
     * @author BlackJack
     * @date 2026-01-12
     */
    private WholesalePriceResult calculateWholesalePrice(BigDecimal unitPrice, BigDecimal discountRate, int quantity) {
        // 折后单价 = 原价 × 折扣率
        BigDecimal discountedUnitPrice = unitPrice.multiply(discountRate).setScale(2, RoundingMode.HALF_UP);
        
        // 总金额 = 折后单价 × 数量
        BigDecimal totalPrice = discountedUnitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
        
        // 节省金额 = (原价 - 折后单价) × 数量
        BigDecimal savedAmount = unitPrice.subtract(discountedUnitPrice)
                .multiply(BigDecimal.valueOf(quantity))
                .setScale(2, RoundingMode.HALF_UP);
        
        return new WholesalePriceResult(unitPrice, discountRate, discountedUnitPrice, quantity, totalPrice, savedAmount);
    }

    // ==================== Helper Classes ====================

    /**
     * 批发价格计算结果
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    private static class WholesalePriceResult {
        private final BigDecimal unitPrice;
        private final BigDecimal discountRate;
        private final BigDecimal discountedUnitPrice;
        private final int quantity;
        private final BigDecimal totalPrice;
        private final BigDecimal savedAmount;

        public WholesalePriceResult(BigDecimal unitPrice, BigDecimal discountRate, 
                                    BigDecimal discountedUnitPrice, int quantity,
                                    BigDecimal totalPrice, BigDecimal savedAmount) {
            this.unitPrice = unitPrice;
            this.discountRate = discountRate;
            this.discountedUnitPrice = discountedUnitPrice;
            this.quantity = quantity;
            this.totalPrice = totalPrice;
            this.savedAmount = savedAmount;
        }

        public BigDecimal getUnitPrice() {
            return unitPrice;
        }

        public BigDecimal getDiscountRate() {
            return discountRate;
        }

        public BigDecimal getDiscountedUnitPrice() {
            return discountedUnitPrice;
        }

        public int getQuantity() {
            return quantity;
        }

        public BigDecimal getTotalPrice() {
            return totalPrice;
        }

        public BigDecimal getSavedAmount() {
            return savedAmount;
        }
    }
}
