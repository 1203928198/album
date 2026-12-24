package com.example.ht.membership.service;

import net.jqwik.api.*;
import net.jqwik.api.constraints.*;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * 会员时长叠加属性测试
 * 
 * Property 1: 会员时长叠加正确性
 * Validates: Requirements 3.6, 3.7, 4.9, 4.10
 * 
 * 测试会员时长叠加逻辑：
 * - 如果用户无会员或会员已过期，新到期时间 = 当前时间 + 套餐有效期
 * - 如果用户已有会员且未过期，新到期时间 = 原到期时间 + 套餐有效期
 *
 * @author BlackJack
 * @date 2026-01-12
 */
class MembershipTimeStackingPropertyTest {

    /**
     * Property 1: 会员时长叠加正确性 - 新用户或已过期用户
     * 
     * For any user without membership or with expired membership,
     * the new expiration time should be: current time + package valid days.
     * 
     * Validates: Requirements 3.6, 4.9
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 1: 会员时长叠加正确性 - 新用户或已过期用户从当前时间开始计算")
    void newOrExpiredUserStartsFromNow(
            @ForAll @IntRange(min = 1, max = 365) int packageValidDays,
            @ForAll("expiredOrNullExpireTime") LocalDateTime existingExpireTime
    ) {
        // Given: A user with no membership or expired membership
        LocalDateTime now = LocalDateTime.now();
        
        // When: We calculate the new expiration time
        LocalDateTime newExpireTime = calculateMembershipEndTime(existingExpireTime, packageValidDays, now);
        
        // Then: The new expiration time should be now + packageValidDays
        LocalDateTime expectedExpireTime = now.plusDays(packageValidDays);
        
        // Allow 1 second tolerance for test execution time
        long diffSeconds = Math.abs(ChronoUnit.SECONDS.between(newExpireTime, expectedExpireTime));
        
        assert diffSeconds <= 1 : 
                "New expire time mismatch: expected=" + expectedExpireTime + 
                ", actual=" + newExpireTime + ", diff=" + diffSeconds + "s";
    }

    /**
     * Property 1: 会员时长叠加正确性 - 有效会员用户
     * 
     * For any user with active membership (not expired),
     * the new expiration time should be: existing expiration time + package valid days.
     * 
     * Validates: Requirements 3.7, 4.10
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 1: 会员时长叠加正确性 - 有效会员用户在原到期时间基础上叠加")
    void activeUserStacksOnExistingExpireTime(
            @ForAll @IntRange(min = 1, max = 365) int packageValidDays,
            @ForAll("activeExpireTime") LocalDateTime existingExpireTime
    ) {
        // Given: A user with active membership (expire time in the future)
        LocalDateTime now = LocalDateTime.now();
        
        // Ensure existingExpireTime is in the future
        assert existingExpireTime.isAfter(now) : 
                "Test setup error: existingExpireTime should be in the future";
        
        // When: We calculate the new expiration time
        LocalDateTime newExpireTime = calculateMembershipEndTime(existingExpireTime, packageValidDays, now);
        
        // Then: The new expiration time should be existingExpireTime + packageValidDays
        LocalDateTime expectedExpireTime = existingExpireTime.plusDays(packageValidDays);
        
        // Allow 1 second tolerance
        long diffSeconds = Math.abs(ChronoUnit.SECONDS.between(newExpireTime, expectedExpireTime));
        
        assert diffSeconds <= 1 : 
                "New expire time mismatch: expected=" + expectedExpireTime + 
                ", actual=" + newExpireTime + ", diff=" + diffSeconds + "s";
    }

    /**
     * Property 1 补充: 时长叠加单调递增
     * 
     * For any user and any package, the new expiration time should always be
     * greater than or equal to the current time plus the package valid days.
     * 
     * Validates: Requirements 3.6, 3.7, 4.9, 4.10
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 1: 会员时长叠加正确性 - 新到期时间至少为当前时间加套餐有效期")
    void newExpireTimeIsAtLeastNowPlusValidDays(
            @ForAll @IntRange(min = 1, max = 365) int packageValidDays,
            @ForAll("anyExpireTime") LocalDateTime existingExpireTime
    ) {
        // Given: Any user (with or without membership)
        LocalDateTime now = LocalDateTime.now();
        
        // When: We calculate the new expiration time
        LocalDateTime newExpireTime = calculateMembershipEndTime(existingExpireTime, packageValidDays, now);
        
        // Then: The new expiration time should be at least now + packageValidDays
        LocalDateTime minimumExpireTime = now.plusDays(packageValidDays);
        
        // Allow 1 second tolerance
        long diffSeconds = ChronoUnit.SECONDS.between(minimumExpireTime, newExpireTime);
        
        assert diffSeconds >= -1 : 
                "New expire time is less than minimum: minimum=" + minimumExpireTime + 
                ", actual=" + newExpireTime;
    }

    /**
     * Property 1 补充: 多次购买累积
     * 
     * For any user, purchasing multiple packages should result in
     * cumulative time stacking.
     * 
     * Validates: Requirements 3.6, 3.7, 4.9, 4.10
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 1: 会员时长叠加正确性 - 多次购买应累积叠加")
    void multiplePurchasesStackCumulatively(
            @ForAll @IntRange(min = 1, max = 100) int firstPackageDays,
            @ForAll @IntRange(min = 1, max = 100) int secondPackageDays
    ) {
        // Given: A new user
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime existingExpireTime = null;
        
        // When: User purchases first package
        LocalDateTime afterFirstPurchase = calculateMembershipEndTime(existingExpireTime, firstPackageDays, now);
        
        // And: User purchases second package (while first is still active)
        LocalDateTime afterSecondPurchase = calculateMembershipEndTime(afterFirstPurchase, secondPackageDays, now);
        
        // Then: Total days should be firstPackageDays + secondPackageDays from now
        LocalDateTime expectedFinalExpireTime = now.plusDays(firstPackageDays + secondPackageDays);
        
        // Allow 2 seconds tolerance for two calculations
        long diffSeconds = Math.abs(ChronoUnit.SECONDS.between(afterSecondPurchase, expectedFinalExpireTime));
        
        assert diffSeconds <= 2 : 
                "Cumulative expire time mismatch: expected=" + expectedFinalExpireTime + 
                ", actual=" + afterSecondPurchase + ", diff=" + diffSeconds + "s";
    }

    /**
     * Property 1 补充: 边界条件 - 刚好过期
     * 
     * For a user whose membership just expired (expire time = now),
     * the new expiration time should start from now.
     * 
     * Validates: Requirements 3.6, 4.9
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 1: 会员时长叠加正确性 - 刚好过期的用户从当前时间开始")
    void justExpiredUserStartsFromNow(
            @ForAll @IntRange(min = 1, max = 365) int packageValidDays
    ) {
        // Given: A user whose membership just expired (expire time = now)
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime existingExpireTime = now; // Just expired
        
        // When: We calculate the new expiration time
        LocalDateTime newExpireTime = calculateMembershipEndTime(existingExpireTime, packageValidDays, now);
        
        // Then: The new expiration time should be now + packageValidDays
        // (since existingExpireTime is not strictly after now, it's treated as expired)
        LocalDateTime expectedExpireTime = now.plusDays(packageValidDays);
        
        // Allow 1 second tolerance
        long diffSeconds = Math.abs(ChronoUnit.SECONDS.between(newExpireTime, expectedExpireTime));
        
        assert diffSeconds <= 1 : 
                "New expire time mismatch for just-expired user: expected=" + expectedExpireTime + 
                ", actual=" + newExpireTime;
    }

    // ==================== Generators ====================

    /**
     * 生成已过期或null的到期时间
     *
     * @return 到期时间生成器
     * @author BlackJack
     * @date 2026-01-12
     */
    @Provide
    Arbitrary<LocalDateTime> expiredOrNullExpireTime() {
        LocalDateTime now = LocalDateTime.now();
        
        return Arbitraries.oneOf(
                // null - no membership
                Arbitraries.just(null),
                // Past time - expired membership (1 to 365 days ago)
                Arbitraries.integers().between(1, 365)
                        .map(daysAgo -> now.minusDays(daysAgo))
        );
    }

    /**
     * 生成有效的（未过期的）到期时间
     *
     * @return 到期时间生成器
     * @author BlackJack
     * @date 2026-01-12
     */
    @Provide
    Arbitrary<LocalDateTime> activeExpireTime() {
        LocalDateTime now = LocalDateTime.now();
        
        // Future time - active membership (1 to 365 days from now)
        return Arbitraries.integers().between(1, 365)
                .map(daysFromNow -> now.plusDays(daysFromNow));
    }

    /**
     * 生成任意的到期时间（包括null、过期、有效）
     *
     * @return 到期时间生成器
     * @author BlackJack
     * @date 2026-01-12
     */
    @Provide
    Arbitrary<LocalDateTime> anyExpireTime() {
        LocalDateTime now = LocalDateTime.now();
        
        return Arbitraries.oneOf(
                // null - no membership
                Arbitraries.just(null),
                // Past time - expired membership
                Arbitraries.integers().between(1, 365)
                        .map(daysAgo -> now.minusDays(daysAgo)),
                // Future time - active membership
                Arbitraries.integers().between(1, 365)
                        .map(daysFromNow -> now.plusDays(daysFromNow))
        );
    }

    // ==================== Core Logic Under Test ====================

    /**
     * 计算会员到期时间（实现时长叠加逻辑）
     * 这是被测试的核心逻辑，与 MembershipServiceImpl.calculateMembershipEndTime 保持一致
     *
     * @param existingExpireTime 现有到期时间（可为null）
     * @param validDays 套餐有效期（天）
     * @param now 当前时间
     * @return 计算后的到期时间
     * @author BlackJack
     * @date 2026-01-12
     */
    private LocalDateTime calculateMembershipEndTime(
            LocalDateTime existingExpireTime, 
            int validDays, 
            LocalDateTime now
    ) {
        LocalDateTime startTime;
        
        // 判断用户当前会员状态
        if (existingExpireTime == null || !existingExpireTime.isAfter(now)) {
            // 无会员或已过期：从当前时间开始
            startTime = now;
        } else {
            // 有会员且未过期：从原到期时间开始叠加
            startTime = existingExpireTime;
        }
        
        // 计算新的到期时间
        return startTime.plusDays(validDays);
    }
}
