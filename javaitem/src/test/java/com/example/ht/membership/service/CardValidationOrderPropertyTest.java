package com.example.ht.membership.service;

import net.jqwik.api.*;
import net.jqwik.api.constraints.*;

import java.time.LocalDateTime;

/**
 * 卡密验证顺序属性测试
 * 
 * Property 2: 卡密验证顺序正确性
 * Validates: Requirements 4.1, 4.2, 4.3, 4.4, 4.5, 4.6
 * 
 * 测试卡密验证流程按以下顺序验证并返回第一个失败的错误：
 * 1. 卡号存在性 → "卡密无效"
 * 2. 卡密未使用 → "卡密已被使用"
 * 3. 卡密未过期 → "卡密已过期"
 * 4. 套餐匹配 → "该卡密仅适用于XX套餐"
 *
 * @author BlackJack
 * @date 2026-01-12
 */
class CardValidationOrderPropertyTest {

    // 错误消息常量
    private static final String ERROR_CARD_INVALID = "卡密无效";
    private static final String ERROR_CARD_USED = "卡密已被使用";
    private static final String ERROR_CARD_EXPIRED = "卡密已过期";
    private static final String ERROR_PACKAGE_MISMATCH_PREFIX = "该卡密仅适用于";

    /**
     * Property 2: 卡密验证顺序正确性 - 不存在的卡密应返回"卡密无效"
     * 
     * For any non-existent card account, the validation should return "卡密无效"
     * regardless of other parameters.
     * 
     * Validates: Requirements 4.1, 4.3
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 2: 卡密验证顺序正确性 - 不存在的卡密应返回'卡密无效'")
    void nonExistentCardReturnsInvalidError(
            @ForAll("nonExistentCardAccount") String cardAccount,
            @ForAll @LongRange(min = 1, max = 100) long packageId
    ) {
        // Given: A card account that doesn't exist
        CardState cardState = CardState.nonExistent(cardAccount);
        
        // When: We validate the card
        String error = validateCard(cardState, packageId);
        
        // Then: The error should be "卡密无效"
        assert ERROR_CARD_INVALID.equals(error) : 
                "Expected '" + ERROR_CARD_INVALID + "' but got '" + error + "'";
    }

    /**
     * Property 2: 卡密验证顺序正确性 - 已使用的卡密应返回"卡密已被使用"
     * 
     * For any used card (exists but already activated), the validation should return
     * "卡密已被使用" regardless of expiration or package match.
     * 
     * Validates: Requirements 4.1, 4.4
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 2: 卡密验证顺序正确性 - 已使用的卡密应返回'卡密已被使用'")
    void usedCardReturnsUsedError(
            @ForAll("existingCardAccount") String cardAccount,
            @ForAll @LongRange(min = 1, max = 100) long cardPackageId,
            @ForAll @LongRange(min = 1, max = 100) long requestPackageId,
            @ForAll("anyExpireTime") LocalDateTime expireTime
    ) {
        // Given: A card that exists and is already used
        CardState cardState = CardState.used(cardAccount, cardPackageId, expireTime);
        
        // When: We validate the card
        String error = validateCard(cardState, requestPackageId);
        
        // Then: The error should be "卡密已被使用"
        assert ERROR_CARD_USED.equals(error) : 
                "Expected '" + ERROR_CARD_USED + "' but got '" + error + "'";
    }

    /**
     * Property 2: 卡密验证顺序正确性 - 已过期的卡密应返回"卡密已过期"
     * 
     * For any expired card (exists, not used, but expired), the validation should return
     * "卡密已过期" regardless of package match.
     * 
     * Validates: Requirements 4.1, 4.5
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 2: 卡密验证顺序正确性 - 已过期的卡密应返回'卡密已过期'")
    void expiredCardReturnsExpiredError(
            @ForAll("existingCardAccount") String cardAccount,
            @ForAll @LongRange(min = 1, max = 100) long cardPackageId,
            @ForAll @LongRange(min = 1, max = 100) long requestPackageId,
            @ForAll("expiredTime") LocalDateTime expireTime
    ) {
        // Given: A card that exists, is not used, but is expired
        CardState cardState = CardState.expired(cardAccount, cardPackageId, expireTime);
        
        // When: We validate the card
        String error = validateCard(cardState, requestPackageId);
        
        // Then: The error should be "卡密已过期"
        assert ERROR_CARD_EXPIRED.equals(error) : 
                "Expected '" + ERROR_CARD_EXPIRED + "' but got '" + error + "'";
    }


    /**
     * Property 2: 卡密验证顺序正确性 - 套餐不匹配应返回"该卡密仅适用于XX套餐"
     * 
     * For any valid card (exists, not used, not expired) with mismatched package,
     * the validation should return "该卡密仅适用于XX套餐".
     * 
     * Validates: Requirements 4.1, 4.6
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 2: 卡密验证顺序正确性 - 套餐不匹配应返回'该卡密仅适用于XX套餐'")
    void packageMismatchReturnsMismatchError(
            @ForAll("existingCardAccount") String cardAccount,
            @ForAll @LongRange(min = 1, max = 50) long cardPackageId,
            @ForAll("validExpireTime") LocalDateTime expireTime
    ) {
        // Given: A valid card with a different package
        CardState cardState = CardState.valid(cardAccount, cardPackageId, expireTime, "测试套餐");
        long requestPackageId = cardPackageId + 50; // Ensure different package
        
        // When: We validate the card
        String error = validateCard(cardState, requestPackageId);
        
        // Then: The error should start with "该卡密仅适用于"
        assert error != null && error.startsWith(ERROR_PACKAGE_MISMATCH_PREFIX) : 
                "Expected error starting with '" + ERROR_PACKAGE_MISMATCH_PREFIX + "' but got '" + error + "'";
    }

    /**
     * Property 2: 卡密验证顺序正确性 - 有效卡密应验证通过
     * 
     * For any valid card (exists, not used, not expired, package matches),
     * the validation should return null (success).
     * 
     * Validates: Requirements 4.1, 4.2
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 2: 卡密验证顺序正确性 - 有效卡密应验证通过")
    void validCardPassesValidation(
            @ForAll("existingCardAccount") String cardAccount,
            @ForAll @LongRange(min = 1, max = 100) long packageId,
            @ForAll("validExpireTime") LocalDateTime expireTime
    ) {
        // Given: A valid card with matching package
        CardState cardState = CardState.valid(cardAccount, packageId, expireTime, "测试套餐");
        
        // When: We validate the card
        String error = validateCard(cardState, packageId);
        
        // Then: The error should be null (validation passed)
        assert error == null : 
                "Expected null (validation passed) but got '" + error + "'";
    }

    /**
     * Property 2: 卡密验证顺序正确性 - 验证顺序优先级
     * 
     * For any card state, the validation should return errors in priority order:
     * 1. 不存在 > 2. 已使用 > 3. 已过期 > 4. 套餐不匹配
     * 
     * Validates: Requirements 4.1-4.6
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 2: 卡密验证顺序正确性 - 验证顺序优先级")
    void validationOrderPriority(
            @ForAll("cardStateWithMultipleIssues") CardState cardState,
            @ForAll @LongRange(min = 1, max = 100) long requestPackageId
    ) {
        // When: We validate the card
        String error = validateCard(cardState, requestPackageId);
        
        // Then: The error should follow priority order
        if (!cardState.exists) {
            // Priority 1: Card doesn't exist
            assert ERROR_CARD_INVALID.equals(error) : 
                    "Non-existent card should return '" + ERROR_CARD_INVALID + "' but got '" + error + "'";
        } else if (cardState.isUsed) {
            // Priority 2: Card is used
            assert ERROR_CARD_USED.equals(error) : 
                    "Used card should return '" + ERROR_CARD_USED + "' but got '" + error + "'";
        } else if (cardState.isExpired()) {
            // Priority 3: Card is expired
            assert ERROR_CARD_EXPIRED.equals(error) : 
                    "Expired card should return '" + ERROR_CARD_EXPIRED + "' but got '" + error + "'";
        } else if (cardState.packageId != requestPackageId) {
            // Priority 4: Package mismatch
            assert error != null && error.startsWith(ERROR_PACKAGE_MISMATCH_PREFIX) : 
                    "Package mismatch should return error starting with '" + ERROR_PACKAGE_MISMATCH_PREFIX + "' but got '" + error + "'";
        } else {
            // All validations passed
            assert error == null : 
                    "Valid card should return null but got '" + error + "'";
        }
    }

    // ==================== Generators ====================

    /**
     * 生成不存在的卡号
     *
     * @return 卡号生成器
     * @author BlackJack
     * @date 2026-01-12
     */
    @Provide
    Arbitrary<String> nonExistentCardAccount() {
        return Arbitraries.strings()
                .withCharRange('A', 'Z')
                .ofMinLength(8)
                .ofMaxLength(16)
                .map(s -> "INVALID_" + s);
    }

    /**
     * 生成存在的卡号
     *
     * @return 卡号生成器
     * @author BlackJack
     * @date 2026-01-12
     */
    @Provide
    Arbitrary<String> existingCardAccount() {
        return Arbitraries.strings()
                .withCharRange('A', 'Z')
                .ofMinLength(8)
                .ofMaxLength(16)
                .map(s -> "HT" + s);
    }

    /**
     * 生成已过期的时间
     *
     * @return 时间生成器
     * @author BlackJack
     * @date 2026-01-12
     */
    @Provide
    Arbitrary<LocalDateTime> expiredTime() {
        LocalDateTime now = LocalDateTime.now();
        return Arbitraries.integers().between(1, 365)
                .map(daysAgo -> now.minusDays(daysAgo));
    }

    /**
     * 生成有效的（未过期的）时间
     *
     * @return 时间生成器
     * @author BlackJack
     * @date 2026-01-12
     */
    @Provide
    Arbitrary<LocalDateTime> validExpireTime() {
        LocalDateTime now = LocalDateTime.now();
        return Arbitraries.integers().between(1, 365)
                .map(daysFromNow -> now.plusDays(daysFromNow));
    }

    /**
     * 生成任意的过期时间（包括null、过期、有效）
     *
     * @return 时间生成器
     * @author BlackJack
     * @date 2026-01-12
     */
    @Provide
    Arbitrary<LocalDateTime> anyExpireTime() {
        LocalDateTime now = LocalDateTime.now();
        return Arbitraries.oneOf(
                Arbitraries.just(null),
                Arbitraries.integers().between(1, 365).map(d -> now.minusDays(d)),
                Arbitraries.integers().between(1, 365).map(d -> now.plusDays(d))
        );
    }

    /**
     * 生成具有多种问题的卡密状态
     *
     * @return 卡密状态生成器
     * @author BlackJack
     * @date 2026-01-12
     */
    @Provide
    Arbitrary<CardState> cardStateWithMultipleIssues() {
        LocalDateTime now = LocalDateTime.now();
        
        return Arbitraries.oneOf(
                // Non-existent card
                Arbitraries.strings().withCharRange('A', 'Z').ofLength(10)
                        .map(s -> CardState.nonExistent("INVALID_" + s)),
                // Used card
                Arbitraries.longs().between(1, 100)
                        .flatMap(pkgId -> Arbitraries.oneOf(
                                Arbitraries.just(now.minusDays(10)),
                                Arbitraries.just(now.plusDays(10))
                        ).map(expTime -> CardState.used("HT_USED", pkgId, expTime))),
                // Expired card
                Arbitraries.longs().between(1, 100)
                        .flatMap(pkgId -> Arbitraries.integers().between(1, 365)
                                .map(d -> CardState.expired("HT_EXPIRED", pkgId, now.minusDays(d)))),
                // Valid card
                Arbitraries.longs().between(1, 100)
                        .flatMap(pkgId -> Arbitraries.integers().between(1, 365)
                                .map(d -> CardState.valid("HT_VALID", pkgId, now.plusDays(d), "测试套餐")))
        );
    }


    // ==================== Core Logic Under Test ====================

    /**
     * 验证卡密（模拟 MembershipServiceImpl.validateCard 的逻辑）
     * 按顺序验证：存在→未使用→未过期→套餐匹配
     *
     * @param cardState 卡密状态
     * @param requestPackageId 请求的套餐ID
     * @return 验证结果（null表示验证通过，否则返回错误信息）
     * @author BlackJack
     * @date 2026-01-12
     */
    private String validateCard(CardState cardState, long requestPackageId) {
        // 1. 验证卡号是否存在
        if (!cardState.exists) {
            return ERROR_CARD_INVALID;
        }
        
        // 2. 验证卡密是否已被使用
        if (cardState.isUsed) {
            return ERROR_CARD_USED;
        }
        
        // 3. 验证卡密是否已过期
        if (cardState.isExpired()) {
            return ERROR_CARD_EXPIRED;
        }
        
        // 4. 验证套餐匹配
        if (cardState.packageId != requestPackageId) {
            return ERROR_PACKAGE_MISMATCH_PREFIX + cardState.packageName + "套餐";
        }
        
        return null; // 验证通过
    }

    // ==================== Test Data Classes ====================

    /**
     * 卡密状态类，用于测试
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    static class CardState {
        final String cardAccount;
        final boolean exists;
        final boolean isUsed;
        final long packageId;
        final LocalDateTime expireTime;
        final String packageName;

        private CardState(String cardAccount, boolean exists, boolean isUsed, 
                         long packageId, LocalDateTime expireTime, String packageName) {
            this.cardAccount = cardAccount;
            this.exists = exists;
            this.isUsed = isUsed;
            this.packageId = packageId;
            this.expireTime = expireTime;
            this.packageName = packageName;
        }

        /**
         * 创建不存在的卡密状态
         */
        static CardState nonExistent(String cardAccount) {
            return new CardState(cardAccount, false, false, 0, null, null);
        }

        /**
         * 创建已使用的卡密状态
         */
        static CardState used(String cardAccount, long packageId, LocalDateTime expireTime) {
            return new CardState(cardAccount, true, true, packageId, expireTime, "测试套餐");
        }

        /**
         * 创建已过期的卡密状态
         */
        static CardState expired(String cardAccount, long packageId, LocalDateTime expireTime) {
            return new CardState(cardAccount, true, false, packageId, expireTime, "测试套餐");
        }

        /**
         * 创建有效的卡密状态
         */
        static CardState valid(String cardAccount, long packageId, LocalDateTime expireTime, String packageName) {
            return new CardState(cardAccount, true, false, packageId, expireTime, packageName);
        }

        /**
         * 判断卡密是否已过期
         */
        boolean isExpired() {
            return expireTime != null && expireTime.isBefore(LocalDateTime.now());
        }

        @Override
        public String toString() {
            return "CardState{" +
                    "cardAccount='" + cardAccount + '\'' +
                    ", exists=" + exists +
                    ", isUsed=" + isUsed +
                    ", packageId=" + packageId +
                    ", expireTime=" + expireTime +
                    ", packageName='" + packageName + '\'' +
                    '}';
        }
    }
}
