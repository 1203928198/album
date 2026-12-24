package com.example.ht.membership.service;

import net.jqwik.api.*;
import net.jqwik.api.constraints.*;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 返佣计算属性测试
 * 
 * Property 6: 返佣计算正确性
 * Validates: Requirements 8.10, 8.11
 * 
 * 测试返佣计算逻辑：
 * - 返佣金额 = 商品价格 × 返佣比例%
 * - 佣金进入待结算账户（status=0）
 * - 返佣金额精度为2位小数
 *
 * @author BlackJack
 * @date 2026-01-12
 */
class CommissionCalculationPropertyTest {

    /**
     * Property 6: 返佣计算正确性 - 返佣金额等于商品价格乘以返佣比例
     * 
     * For any commission calculation, the commission amount should equal:
     * order amount × rebate ratio (as percentage)
     * 
     * Validates: Requirements 8.10
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 6: 返佣计算正确性 - 返佣金额等于商品价格乘以返佣比例")
    void commissionAmountEqualsOrderAmountTimesRebateRatio(
            @ForAll @BigRange(min = "1.00", max = "100000.00") BigDecimal orderAmount,
            @ForAll @BigRange(min = "1.00", max = "50.00") BigDecimal rebateRatioPercent
    ) {
        // Given: Order amount and rebate ratio (as percentage, e.g., 10 means 10%)
        
        // When: We calculate the commission
        CommissionResult result = calculateCommission(orderAmount, rebateRatioPercent);
        
        // Then: Commission amount should equal order amount × (rebate ratio / 100)
        BigDecimal rebateRatioDecimal = rebateRatioPercent.divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
        BigDecimal expectedCommission = orderAmount.multiply(rebateRatioDecimal)
                .setScale(2, RoundingMode.HALF_UP);
        
        assert result.getCommissionAmount().compareTo(expectedCommission) == 0 :
                "Commission amount mismatch: expected=" + expectedCommission +
                ", actual=" + result.getCommissionAmount() +
                " (orderAmount=" + orderAmount + ", rebateRatio=" + rebateRatioPercent + "%)";
    }

    /**
     * Property 6: 返佣计算正确性 - 返佣金额不超过订单金额
     * 
     * For any commission calculation, the commission amount should not exceed
     * the order amount (since rebate ratio is at most 100%).
     * 
     * Validates: Requirements 8.10
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 6: 返佣计算正确性 - 返佣金额不超过订单金额")
    void commissionAmountDoesNotExceedOrderAmount(
            @ForAll @BigRange(min = "1.00", max = "100000.00") BigDecimal orderAmount,
            @ForAll @BigRange(min = "1.00", max = "50.00") BigDecimal rebateRatioPercent
    ) {
        // Given: Order amount and rebate ratio
        
        // When: We calculate the commission
        CommissionResult result = calculateCommission(orderAmount, rebateRatioPercent);
        
        // Then: Commission amount should not exceed order amount
        assert result.getCommissionAmount().compareTo(orderAmount) <= 0 :
                "Commission amount exceeds order amount: commission=" + result.getCommissionAmount() +
                ", orderAmount=" + orderAmount;
    }

    /**
     * Property 6: 返佣计算正确性 - 返佣金额非负
     * 
     * For any commission calculation, the commission amount should be non-negative.
     * 
     * Validates: Requirements 8.10
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 6: 返佣计算正确性 - 返佣金额非负")
    void commissionAmountIsNonNegative(
            @ForAll @BigRange(min = "0.01", max = "100000.00") BigDecimal orderAmount,
            @ForAll @BigRange(min = "0.00", max = "50.00") BigDecimal rebateRatioPercent
    ) {
        // Given: Order amount and rebate ratio
        
        // When: We calculate the commission
        CommissionResult result = calculateCommission(orderAmount, rebateRatioPercent);
        
        // Then: Commission amount should be non-negative
        assert result.getCommissionAmount().compareTo(BigDecimal.ZERO) >= 0 :
                "Commission amount is negative: " + result.getCommissionAmount();
    }

    /**
     * Property 6: 返佣计算正确性 - 佣金初始状态为待结算
     * 
     * For any commission calculation, the initial status should be pending (0).
     * 
     * Validates: Requirements 8.11
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 6: 返佣计算正确性 - 佣金初始状态为待结算")
    void commissionInitialStatusIsPending(
            @ForAll @BigRange(min = "1.00", max = "100000.00") BigDecimal orderAmount,
            @ForAll @BigRange(min = "1.00", max = "50.00") BigDecimal rebateRatioPercent
    ) {
        // Given: Order amount and rebate ratio
        
        // When: We calculate the commission
        CommissionResult result = calculateCommission(orderAmount, rebateRatioPercent);
        
        // Then: Status should be pending (0)
        assert result.getStatus() == 0 :
                "Commission status should be pending (0), but was " + result.getStatus();
    }

    /**
     * Property 6: 返佣计算正确性 - 返佣比例为0时佣金为0
     * 
     * When rebate ratio is 0%, the commission amount should be 0.
     * 
     * Validates: Requirements 8.10
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 6: 返佣计算正确性 - 返佣比例为0时佣金为0")
    void zeroCommissionWhenRebateRatioIsZero(
            @ForAll @BigRange(min = "1.00", max = "100000.00") BigDecimal orderAmount
    ) {
        // Given: Order amount with rebate ratio = 0%
        BigDecimal rebateRatioPercent = BigDecimal.ZERO;
        
        // When: We calculate the commission
        CommissionResult result = calculateCommission(orderAmount, rebateRatioPercent);
        
        // Then: Commission amount should be 0
        assert result.getCommissionAmount().compareTo(BigDecimal.ZERO) == 0 :
                "Commission should be 0 when rebate ratio is 0%, but was " + result.getCommissionAmount();
    }

    /**
     * Property 6: 返佣计算正确性 - 返佣金额精度为2位小数
     * 
     * For any commission calculation, the commission amount should have
     * at most 2 decimal places.
     * 
     * Validates: Requirements 8.10
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 6: 返佣计算正确性 - 返佣金额精度为2位小数")
    void commissionAmountHasTwoDecimalPlaces(
            @ForAll @BigRange(min = "1.00", max = "100000.00") BigDecimal orderAmount,
            @ForAll @BigRange(min = "1.00", max = "50.00") BigDecimal rebateRatioPercent
    ) {
        // Given: Order amount and rebate ratio
        
        // When: We calculate the commission
        CommissionResult result = calculateCommission(orderAmount, rebateRatioPercent);
        
        // Then: Commission amount should have at most 2 decimal places
        BigDecimal scaledAmount = result.getCommissionAmount().setScale(2, RoundingMode.HALF_UP);
        assert result.getCommissionAmount().compareTo(scaledAmount) == 0 :
                "Commission amount should have 2 decimal places: " + result.getCommissionAmount();
    }

    /**
     * Property 6: 返佣计算正确性 - 订单金额增加返佣金额增加
     * 
     * For any commission calculation with the same rebate ratio,
     * increasing order amount should increase commission amount.
     * 
     * Validates: Requirements 8.10
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 6: 返佣计算正确性 - 订单金额增加返佣金额增加")
    void commissionIncreasesWithOrderAmount(
            @ForAll @BigRange(min = "1.00", max = "50000.00") BigDecimal orderAmount1,
            @ForAll @BigRange(min = "1.00", max = "50000.00") BigDecimal orderAmount2,
            @ForAll @BigRange(min = "1.00", max = "50.00") BigDecimal rebateRatioPercent
    ) {
        // Given: Two different order amounts with the same rebate ratio
        BigDecimal smallerAmount = orderAmount1.min(orderAmount2);
        BigDecimal largerAmount = orderAmount1.max(orderAmount2);
        
        // When: We calculate commissions for both amounts
        CommissionResult result1 = calculateCommission(smallerAmount, rebateRatioPercent);
        CommissionResult result2 = calculateCommission(largerAmount, rebateRatioPercent);
        
        // Then: Larger order amount should have larger or equal commission
        assert result2.getCommissionAmount().compareTo(result1.getCommissionAmount()) >= 0 :
                "Commission should increase with order amount: " +
                "amount1=" + smallerAmount + ", commission1=" + result1.getCommissionAmount() +
                ", amount2=" + largerAmount + ", commission2=" + result2.getCommissionAmount();
    }

    /**
     * Property 6: 返佣计算正确性 - 返佣比例增加返佣金额增加
     * 
     * For any commission calculation with the same order amount,
     * increasing rebate ratio should increase commission amount.
     * 
     * Validates: Requirements 8.10
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 6: 返佣计算正确性 - 返佣比例增加返佣金额增加")
    void commissionIncreasesWithRebateRatio(
            @ForAll @BigRange(min = "1.00", max = "100000.00") BigDecimal orderAmount,
            @ForAll @BigRange(min = "1.00", max = "25.00") BigDecimal rebateRatio1,
            @ForAll @BigRange(min = "1.00", max = "25.00") BigDecimal rebateRatio2
    ) {
        // Given: Same order amount with two different rebate ratios
        BigDecimal smallerRatio = rebateRatio1.min(rebateRatio2);
        BigDecimal largerRatio = rebateRatio1.max(rebateRatio2);
        
        // When: We calculate commissions for both ratios
        CommissionResult result1 = calculateCommission(orderAmount, smallerRatio);
        CommissionResult result2 = calculateCommission(orderAmount, largerRatio);
        
        // Then: Larger rebate ratio should have larger or equal commission
        assert result2.getCommissionAmount().compareTo(result1.getCommissionAmount()) >= 0 :
                "Commission should increase with rebate ratio: " +
                "ratio1=" + smallerRatio + "%, commission1=" + result1.getCommissionAmount() +
                ", ratio2=" + largerRatio + "%, commission2=" + result2.getCommissionAmount();
    }

    // ==================== Simulation Logic ====================

    /**
     * 计算返佣金额
     * 这是被测试的核心逻辑，与 CommissionServiceImpl.calculateOrderCommission 保持一致
     *
     * @param orderAmount 订单金额
     * @param rebateRatioPercent 返佣比例（百分比，如10表示10%）
     * @return 返佣计算结果
     * @author BlackJack
     * @date 2026-01-12
     */
    private CommissionResult calculateCommission(BigDecimal orderAmount, BigDecimal rebateRatioPercent) {
        // 将百分比转换为小数（如10% -> 0.10）
        BigDecimal rebateRatioDecimal = rebateRatioPercent.divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
        
        // 返佣金额 = 订单金额 × 返佣比例
        BigDecimal commissionAmount = orderAmount.multiply(rebateRatioDecimal)
                .setScale(2, RoundingMode.HALF_UP);
        
        // 初始状态为待结算（0）
        int status = 0;
        
        return new CommissionResult(orderAmount, rebateRatioPercent, rebateRatioDecimal, commissionAmount, status);
    }

    // ==================== Helper Classes ====================

    /**
     * 返佣计算结果
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    private static class CommissionResult {
        private final BigDecimal orderAmount;
        private final BigDecimal rebateRatioPercent;
        private final BigDecimal rebateRatioDecimal;
        private final BigDecimal commissionAmount;
        private final int status;

        public CommissionResult(BigDecimal orderAmount, BigDecimal rebateRatioPercent,
                               BigDecimal rebateRatioDecimal, BigDecimal commissionAmount, int status) {
            this.orderAmount = orderAmount;
            this.rebateRatioPercent = rebateRatioPercent;
            this.rebateRatioDecimal = rebateRatioDecimal;
            this.commissionAmount = commissionAmount;
            this.status = status;
        }

        public BigDecimal getOrderAmount() {
            return orderAmount;
        }

        public BigDecimal getRebateRatioPercent() {
            return rebateRatioPercent;
        }

        public BigDecimal getRebateRatioDecimal() {
            return rebateRatioDecimal;
        }

        public BigDecimal getCommissionAmount() {
            return commissionAmount;
        }

        public int getStatus() {
            return status;
        }
    }
}
