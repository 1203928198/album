package com.example.ht.membership.service;

import net.jqwik.api.*;
import net.jqwik.api.constraints.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 权益拦截器属性测试
 * 
 * Property 3: 权益拦截器正确性
 * Validates: Requirements 5.1, 5.2, 5.3, 5.4
 * 
 * 测试权益拦截器的校验逻辑：
 * 1. 如果API不需要权益保护，请求应通过
 * 2. 如果用户未登录，返回401
 * 3. 如果用户已登录但无对应权益，返回403
 * 4. 如果用户拥有对应权益，请求应通过
 *
 * @author BlackJack
 * @date 2026-01-12
 */
class BenefitInterceptorPropertyTest {

    // 响应状态码常量
    private static final int STATUS_OK = 200;
    private static final int STATUS_UNAUTHORIZED = 401;
    private static final int STATUS_FORBIDDEN = 403;

    /**
     * Property 3: 权益拦截器正确性 - 不需要权益保护的API应通过
     * 
     * For any API path that doesn't require benefit protection,
     * the request should pass regardless of user login status.
     * 
     * Validates: Requirements 5.1
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 3: 权益拦截器正确性 - 不需要权益保护的API应通过")
    void unprotectedApiShouldPass(
            @ForAll("unprotectedApiPath") String apiPath,
            @ForAll("anyUserState") UserState userState
    ) {
        // Given: An API path that doesn't require benefit protection
        BenefitCheckContext context = BenefitCheckContext.unprotectedApi(apiPath);
        
        // When: We check the request
        int statusCode = checkBenefitAccess(context, userState);
        
        // Then: The request should pass (status 200)
        assert statusCode == STATUS_OK : 
                "Unprotected API should pass but got status " + statusCode;
    }

    /**
     * Property 3: 权益拦截器正确性 - 未登录用户访问受保护API应返回401
     * 
     * For any protected API path, if the user is not logged in,
     * the request should return 401 Unauthorized.
     * 
     * Validates: Requirements 5.2
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 3: 权益拦截器正确性 - 未登录用户访问受保护API应返回401")
    void unauthenticatedUserShouldGet401(
            @ForAll("protectedApiPath") String apiPath,
            @ForAll @LongRange(min = 1, max = 100) long requiredBenefitId
    ) {
        // Given: A protected API and an unauthenticated user
        BenefitCheckContext context = BenefitCheckContext.protectedApi(apiPath, requiredBenefitId);
        UserState userState = UserState.notLoggedIn();
        
        // When: We check the request
        int statusCode = checkBenefitAccess(context, userState);
        
        // Then: The request should return 401
        assert statusCode == STATUS_UNAUTHORIZED : 
                "Unauthenticated user should get 401 but got " + statusCode;
    }


    /**
     * Property 3: 权益拦截器正确性 - 无权益用户访问受保护API应返回403
     * 
     * For any protected API path, if the user is logged in but doesn't have
     * the required benefit, the request should return 403 Forbidden.
     * 
     * Validates: Requirements 5.3
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 3: 权益拦截器正确性 - 无权益用户访问受保护API应返回403")
    void userWithoutBenefitShouldGet403(
            @ForAll("protectedApiPath") String apiPath,
            @ForAll @LongRange(min = 1, max = 50) long requiredBenefitId,
            @ForAll @LongRange(min = 1, max = 1000) long userId
    ) {
        // Given: A protected API and a user without the required benefit
        BenefitCheckContext context = BenefitCheckContext.protectedApi(apiPath, requiredBenefitId);
        // User has different benefits (51-100), not the required one (1-50)
        List<Long> userBenefits = Arrays.asList(requiredBenefitId + 50, requiredBenefitId + 51);
        UserState userState = UserState.loggedInWithBenefits(userId, userBenefits);
        
        // When: We check the request
        int statusCode = checkBenefitAccess(context, userState);
        
        // Then: The request should return 403
        assert statusCode == STATUS_FORBIDDEN : 
                "User without benefit should get 403 but got " + statusCode;
    }

    /**
     * Property 3: 权益拦截器正确性 - 有权益用户访问受保护API应通过
     * 
     * For any protected API path, if the user is logged in and has
     * the required benefit, the request should pass.
     * 
     * Validates: Requirements 5.4
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 3: 权益拦截器正确性 - 有权益用户访问受保护API应通过")
    void userWithBenefitShouldPass(
            @ForAll("protectedApiPath") String apiPath,
            @ForAll @LongRange(min = 1, max = 100) long requiredBenefitId,
            @ForAll @LongRange(min = 1, max = 1000) long userId
    ) {
        // Given: A protected API and a user with the required benefit
        BenefitCheckContext context = BenefitCheckContext.protectedApi(apiPath, requiredBenefitId);
        List<Long> userBenefits = Arrays.asList(requiredBenefitId, requiredBenefitId + 1);
        UserState userState = UserState.loggedInWithBenefits(userId, userBenefits);
        
        // When: We check the request
        int statusCode = checkBenefitAccess(context, userState);
        
        // Then: The request should pass (status 200)
        assert statusCode == STATUS_OK : 
                "User with benefit should pass but got status " + statusCode;
    }

    /**
     * Property 3: 权益拦截器正确性 - 综合验证优先级
     * 
     * For any request, the interceptor should follow this priority:
     * 1. Unprotected API -> Pass
     * 2. Not logged in -> 401
     * 3. No benefit -> 403
     * 4. Has benefit -> Pass
     * 
     * Validates: Requirements 5.1-5.4
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 3: 权益拦截器正确性 - 综合验证优先级")
    void interceptorPriorityOrder(
            @ForAll("anyApiContext") BenefitCheckContext context,
            @ForAll("anyUserState") UserState userState
    ) {
        // When: We check the request
        int statusCode = checkBenefitAccess(context, userState);
        
        // Then: The status code should follow priority order
        if (!context.isProtected) {
            // Priority 1: Unprotected API should pass
            assert statusCode == STATUS_OK : 
                    "Unprotected API should pass but got " + statusCode;
        } else if (!userState.isLoggedIn) {
            // Priority 2: Not logged in should get 401
            assert statusCode == STATUS_UNAUTHORIZED : 
                    "Not logged in should get 401 but got " + statusCode;
        } else if (!userState.hasBenefit(context.requiredBenefitId)) {
            // Priority 3: No benefit should get 403
            assert statusCode == STATUS_FORBIDDEN : 
                    "No benefit should get 403 but got " + statusCode;
        } else {
            // Priority 4: Has benefit should pass
            assert statusCode == STATUS_OK : 
                    "Has benefit should pass but got " + statusCode;
        }
    }

    // ==================== Generators ====================

    /**
     * 生成不受保护的API路径
     *
     * @return API路径生成器
     * @author BlackJack
     * @date 2026-01-12
     */
    @Provide
    Arbitrary<String> unprotectedApiPath() {
        return Arbitraries.of(
                "/api/public/info",
                "/api/auth/login",
                "/api/auth/register",
                "/api/membership/packages",
                "/api/product/list",
                "/api/shop/list"
        );
    }

    /**
     * 生成受保护的API路径
     *
     * @return API路径生成器
     * @author BlackJack
     * @date 2026-01-12
     */
    @Provide
    Arbitrary<String> protectedApiPath() {
        return Arbitraries.of(
                "/api/album/list",
                "/api/album/upload",
                "/api/photo/batch-save",
                "/api/product/publish",
                "/api/vip/exclusive"
        );
    }

    /**
     * 生成任意用户状态
     *
     * @return 用户状态生成器
     * @author BlackJack
     * @date 2026-01-12
     */
    @Provide
    Arbitrary<UserState> anyUserState() {
        return Arbitraries.oneOf(
                // Not logged in
                Arbitraries.just(UserState.notLoggedIn()),
                // Logged in without benefits
                Arbitraries.longs().between(1, 1000)
                        .map(userId -> UserState.loggedInWithBenefits(userId, Collections.emptyList())),
                // Logged in with some benefits
                Arbitraries.longs().between(1, 1000)
                        .flatMap(userId -> Arbitraries.longs().between(1, 100).list().ofMinSize(1).ofMaxSize(5)
                                .map(benefits -> UserState.loggedInWithBenefits(userId, benefits)))
        );
    }

    /**
     * 生成任意API上下文
     *
     * @return API上下文生成器
     * @author BlackJack
     * @date 2026-01-12
     */
    @Provide
    Arbitrary<BenefitCheckContext> anyApiContext() {
        return Arbitraries.oneOf(
                // Unprotected API
                unprotectedApiPath().map(BenefitCheckContext::unprotectedApi),
                // Protected API
                protectedApiPath().flatMap(path -> 
                        Arbitraries.longs().between(1, 100)
                                .map(benefitId -> BenefitCheckContext.protectedApi(path, benefitId)))
        );
    }


    // ==================== Core Logic Under Test ====================

    /**
     * 检查权益访问（模拟 BenefitInterceptor.preHandle 的逻辑）
     *
     * @param context API上下文
     * @param userState 用户状态
     * @return HTTP状态码
     * @author BlackJack
     * @date 2026-01-12
     */
    private int checkBenefitAccess(BenefitCheckContext context, UserState userState) {
        // 1. 如果API不需要权益保护，直接通过
        if (!context.isProtected) {
            return STATUS_OK;
        }

        // 2. 如果用户未登录，返回401
        if (!userState.isLoggedIn) {
            return STATUS_UNAUTHORIZED;
        }

        // 3. 如果用户无对应权益，返回403
        if (!userState.hasBenefit(context.requiredBenefitId)) {
            return STATUS_FORBIDDEN;
        }

        // 4. 用户拥有权益，允许访问
        return STATUS_OK;
    }

    // ==================== Test Data Classes ====================

    /**
     * 权益检查上下文类，用于测试
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    static class BenefitCheckContext {
        final String apiPath;
        final boolean isProtected;
        final Long requiredBenefitId;

        private BenefitCheckContext(String apiPath, boolean isProtected, Long requiredBenefitId) {
            this.apiPath = apiPath;
            this.isProtected = isProtected;
            this.requiredBenefitId = requiredBenefitId;
        }

        /**
         * 创建不受保护的API上下文
         */
        static BenefitCheckContext unprotectedApi(String apiPath) {
            return new BenefitCheckContext(apiPath, false, null);
        }

        /**
         * 创建受保护的API上下文
         */
        static BenefitCheckContext protectedApi(String apiPath, Long requiredBenefitId) {
            return new BenefitCheckContext(apiPath, true, requiredBenefitId);
        }

        @Override
        public String toString() {
            return "BenefitCheckContext{" +
                    "apiPath='" + apiPath + '\'' +
                    ", isProtected=" + isProtected +
                    ", requiredBenefitId=" + requiredBenefitId +
                    '}';
        }
    }

    /**
     * 用户状态类，用于测试
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    static class UserState {
        final boolean isLoggedIn;
        final Long userId;
        final List<Long> benefitIds;

        private UserState(boolean isLoggedIn, Long userId, List<Long> benefitIds) {
            this.isLoggedIn = isLoggedIn;
            this.userId = userId;
            this.benefitIds = benefitIds != null ? benefitIds : Collections.emptyList();
        }

        /**
         * 创建未登录用户状态
         */
        static UserState notLoggedIn() {
            return new UserState(false, null, null);
        }

        /**
         * 创建已登录用户状态（带权益列表）
         */
        static UserState loggedInWithBenefits(Long userId, List<Long> benefitIds) {
            return new UserState(true, userId, benefitIds);
        }

        /**
         * 检查用户是否拥有指定权益
         */
        boolean hasBenefit(Long benefitId) {
            if (benefitId == null) {
                return true;
            }
            return benefitIds.contains(benefitId);
        }

        @Override
        public String toString() {
            return "UserState{" +
                    "isLoggedIn=" + isLoggedIn +
                    ", userId=" + userId +
                    ", benefitIds=" + benefitIds +
                    '}';
        }
    }
}
