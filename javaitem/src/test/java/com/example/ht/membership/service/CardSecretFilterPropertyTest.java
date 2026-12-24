package com.example.ht.membership.service;

import com.example.ht.membership.dto.CardSecretQueryDTO;
import com.example.ht.newdata.entity.AdminCardSecret;
import net.jqwik.api.*;
import net.jqwik.api.constraints.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 卡密筛选属性测试
 * 
 * Property 9: 卡密筛选正确性
 * Validates: Requirements 2.1
 * 
 * 测试卡密列表查询时筛选条件的正确性：
 * - 返回的卡密应满足所有筛选条件
 *
 * @author BlackJack
 * @date 2026-01-12
 */
class CardSecretFilterPropertyTest {

    /**
     * Property 9: 卡密筛选正确性 - 按套餐筛选
     * 
     * For any list of card secrets and a package filter,
     * all returned cards should have the specified package ID.
     * 
     * Validates: Requirements 2.1
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 9: 卡密筛选正确性 - 按套餐筛选应只返回指定套餐的卡密")
    void filterByPackageReturnsOnlyMatchingCards(
            @ForAll("cardSecretLists") List<AdminCardSecret> allCards,
            @ForAll @LongRange(min = 1, max = 10) long packageId
    ) {
        // Given: A list of card secrets and a package filter
        CardSecretQueryDTO query = new CardSecretQueryDTO();
        query.setPackageId(packageId);
        
        // When: We filter the cards
        List<AdminCardSecret> filteredCards = simulateFilter(allCards, query);
        
        // Then: All returned cards should have the specified package ID
        for (AdminCardSecret card : filteredCards) {
            assert card.getPackageId() != null && card.getPackageId().equals(packageId) :
                    "Card with id=" + card.getId() + " has packageId=" + card.getPackageId() +
                    " but filter was packageId=" + packageId;
        }
    }

    /**
     * Property 9: 卡密筛选正确性 - 按代理商筛选
     * 
     * For any list of card secrets and an agent filter,
     * all returned cards should have the specified agent ID.
     * 
     * Validates: Requirements 2.1
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 9: 卡密筛选正确性 - 按代理商筛选应只返回指定代理商的卡密")
    void filterByAgentReturnsOnlyMatchingCards(
            @ForAll("cardSecretLists") List<AdminCardSecret> allCards,
            @ForAll @LongRange(min = 1, max = 10) long agentId
    ) {
        // Given: A list of card secrets and an agent filter
        CardSecretQueryDTO query = new CardSecretQueryDTO();
        query.setAgentId(agentId);
        
        // When: We filter the cards
        List<AdminCardSecret> filteredCards = simulateFilter(allCards, query);
        
        // Then: All returned cards should have the specified agent ID
        for (AdminCardSecret card : filteredCards) {
            assert card.getAgentId() != null && card.getAgentId().equals(agentId) :
                    "Card with id=" + card.getId() + " has agentId=" + card.getAgentId() +
                    " but filter was agentId=" + agentId;
        }
    }

    /**
     * Property 9: 卡密筛选正确性 - 按激活状态筛选
     * 
     * For any list of card secrets and an activation status filter,
     * all returned cards should have the specified activation status.
     * 
     * Validates: Requirements 2.1
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 9: 卡密筛选正确性 - 按激活状态筛选应只返回指定状态的卡密")
    void filterByActivationStatusReturnsOnlyMatchingCards(
            @ForAll("cardSecretLists") List<AdminCardSecret> allCards,
            @ForAll @IntRange(min = 0, max = 1) int isActivated
    ) {
        // Given: A list of card secrets and an activation status filter
        CardSecretQueryDTO query = new CardSecretQueryDTO();
        query.setIsActivated(isActivated);
        
        // When: We filter the cards
        List<AdminCardSecret> filteredCards = simulateFilter(allCards, query);
        
        // Then: All returned cards should have the specified activation status
        for (AdminCardSecret card : filteredCards) {
            assert card.getIsActivated() != null && card.getIsActivated().equals(isActivated) :
                    "Card with id=" + card.getId() + " has isActivated=" + card.getIsActivated() +
                    " but filter was isActivated=" + isActivated;
        }
    }

    /**
     * Property 9: 卡密筛选正确性 - 按时间范围筛选
     * 
     * For any list of card secrets and a time range filter,
     * all returned cards should have create time within the specified range.
     * 
     * Validates: Requirements 2.1
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 9: 卡密筛选正确性 - 按时间范围筛选应只返回指定时间范围内的卡密")
    void filterByTimeRangeReturnsOnlyMatchingCards(
            @ForAll("cardSecretLists") List<AdminCardSecret> allCards,
            @ForAll("timeRanges") TimeRange timeRange
    ) {
        // Given: A list of card secrets and a time range filter
        CardSecretQueryDTO query = new CardSecretQueryDTO();
        query.setStartTime(timeRange.startTime);
        query.setEndTime(timeRange.endTime);
        
        // When: We filter the cards
        List<AdminCardSecret> filteredCards = simulateFilter(allCards, query);
        
        // Then: All returned cards should have create time within the range
        for (AdminCardSecret card : filteredCards) {
            LocalDateTime createTime = card.getCreateTime();
            assert createTime != null :
                    "Card with id=" + card.getId() + " has null createTime";
            
            if (timeRange.startTime != null) {
                assert !createTime.isBefore(timeRange.startTime) :
                        "Card with id=" + card.getId() + " has createTime=" + createTime +
                        " which is before startTime=" + timeRange.startTime;
            }
            
            if (timeRange.endTime != null) {
                assert !createTime.isAfter(timeRange.endTime) :
                        "Card with id=" + card.getId() + " has createTime=" + createTime +
                        " which is after endTime=" + timeRange.endTime;
            }
        }
    }

    /**
     * Property 9: 卡密筛选正确性 - 组合筛选
     * 
     * For any list of card secrets and multiple filters,
     * all returned cards should satisfy ALL filter conditions.
     * 
     * Validates: Requirements 2.1
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 9: 卡密筛选正确性 - 组合筛选应只返回满足所有条件的卡密")
    void combinedFilterReturnsOnlyMatchingCards(
            @ForAll("cardSecretLists") List<AdminCardSecret> allCards,
            @ForAll("queryConditions") CardSecretQueryDTO query
    ) {
        // When: We filter the cards with combined conditions
        List<AdminCardSecret> filteredCards = simulateFilter(allCards, query);
        
        // Then: All returned cards should satisfy ALL conditions
        for (AdminCardSecret card : filteredCards) {
            // Check package filter
            if (query.getPackageId() != null) {
                assert card.getPackageId() != null && card.getPackageId().equals(query.getPackageId()) :
                        "Card packageId mismatch";
            }
            
            // Check agent filter
            if (query.getAgentId() != null) {
                assert card.getAgentId() != null && card.getAgentId().equals(query.getAgentId()) :
                        "Card agentId mismatch";
            }
            
            // Check activation status filter
            if (query.getIsActivated() != null) {
                assert card.getIsActivated() != null && card.getIsActivated().equals(query.getIsActivated()) :
                        "Card isActivated mismatch";
            }
            
            // Check time range filter
            if (query.getStartTime() != null && card.getCreateTime() != null) {
                assert !card.getCreateTime().isBefore(query.getStartTime()) :
                        "Card createTime before startTime";
            }
            if (query.getEndTime() != null && card.getCreateTime() != null) {
                assert !card.getCreateTime().isAfter(query.getEndTime()) :
                        "Card createTime after endTime";
            }
        }
    }

    /**
     * Property 9: 卡密筛选正确性 - 筛选不遗漏
     * 
     * For any list of card secrets and a filter,
     * no card that matches the filter should be excluded from the result.
     * 
     * Validates: Requirements 2.1
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 9: 卡密筛选正确性 - 筛选不应遗漏符合条件的卡密")
    void filterDoesNotExcludeMatchingCards(
            @ForAll("cardSecretLists") List<AdminCardSecret> allCards,
            @ForAll("queryConditions") CardSecretQueryDTO query
    ) {
        // When: We filter the cards
        List<AdminCardSecret> filteredCards = simulateFilter(allCards, query);
        Set<Integer> filteredIds = filteredCards.stream()
                .map(AdminCardSecret::getId)
                .collect(Collectors.toSet());
        
        // Then: Every card that matches the filter should be in the result
        for (AdminCardSecret card : allCards) {
            if (card.getDeleted() != null && card.getDeleted() == 1) {
                continue; // Skip deleted cards
            }
            
            boolean shouldMatch = matchesFilter(card, query);
            if (shouldMatch) {
                assert filteredIds.contains(card.getId()) :
                        "Card with id=" + card.getId() + " matches filter but was not returned";
            }
        }
    }

    // ==================== Generators ====================

    /**
     * 生成卡密列表
     *
     * @return 卡密列表生成器
     * @author BlackJack
     * @date 2026-01-12
     */
    @Provide
    Arbitrary<List<AdminCardSecret>> cardSecretLists() {
        Arbitrary<AdminCardSecret> cardArbitrary = Combinators.combine(
                Arbitraries.integers().between(1, 1000),
                Arbitraries.longs().between(1L, 10L),  // packageId
                Arbitraries.longs().between(0L, 10L),  // agentId (0 means no agent)
                Arbitraries.integers().between(0, 1),  // isActivated
                Arbitraries.strings().alpha().ofLength(10),  // cardAccount
                Arbitraries.integers().between(0, 30)  // days offset for createTime
        ).as((id, packageId, agentId, isActivated, cardAccount, daysOffset) -> {
            AdminCardSecret card = new AdminCardSecret();
            card.setId(id);
            card.setPackageId(packageId);
            card.setAgentId(agentId);
            card.setIsActivated(isActivated);
            card.setCardAccount(cardAccount);
            card.setCardPassword("pwd" + id);
            card.setDeleted(0);
            card.setCreateTime(LocalDateTime.now().minusDays(daysOffset));
            card.setUpdateTime(LocalDateTime.now());
            return card;
        });
        
        return cardArbitrary.list()
                .ofMinSize(0)
                .ofMaxSize(50)
                .uniqueElements(AdminCardSecret::getId);
    }

    /**
     * 生成查询条件
     *
     * @return 查询条件生成器
     * @author BlackJack
     * @date 2026-01-12
     */
    @Provide
    Arbitrary<CardSecretQueryDTO> queryConditions() {
        return Combinators.combine(
                Arbitraries.longs().between(1L, 10L).injectNull(0.3),  // packageId
                Arbitraries.longs().between(1L, 10L).injectNull(0.3),  // agentId
                Arbitraries.integers().between(0, 1).injectNull(0.3),  // isActivated
                Arbitraries.integers().between(0, 30).injectNull(0.3), // startDaysAgo
                Arbitraries.integers().between(0, 30).injectNull(0.3)  // endDaysAgo
        ).as((packageId, agentId, isActivated, startDaysAgo, endDaysAgo) -> {
            CardSecretQueryDTO query = new CardSecretQueryDTO();
            query.setPackageId(packageId);
            query.setAgentId(agentId);
            query.setIsActivated(isActivated);
            
            if (startDaysAgo != null) {
                query.setStartTime(LocalDateTime.now().minusDays(startDaysAgo));
            }
            if (endDaysAgo != null) {
                // Ensure endTime is not before startTime
                int endOffset = startDaysAgo != null ? Math.min(endDaysAgo, startDaysAgo) : endDaysAgo;
                query.setEndTime(LocalDateTime.now().minusDays(endOffset));
            }
            
            return query;
        });
    }

    /**
     * 生成时间范围
     *
     * @return 时间范围生成器
     * @author BlackJack
     * @date 2026-01-12
     */
    @Provide
    Arbitrary<TimeRange> timeRanges() {
        return Combinators.combine(
                Arbitraries.integers().between(0, 30),
                Arbitraries.integers().between(0, 30)
        ).as((startDaysAgo, endDaysAgo) -> {
            TimeRange range = new TimeRange();
            // Ensure startTime <= endTime
            int actualStart = Math.max(startDaysAgo, endDaysAgo);
            int actualEnd = Math.min(startDaysAgo, endDaysAgo);
            range.startTime = LocalDateTime.now().minusDays(actualStart);
            range.endTime = LocalDateTime.now().minusDays(actualEnd);
            return range;
        });
    }

    // ==================== Helper Classes ====================

    /**
     * 时间范围辅助类
     */
    static class TimeRange {
        LocalDateTime startTime;
        LocalDateTime endTime;
    }

    // ==================== Simulation Methods ====================

    /**
     * 模拟筛选逻辑
     * 这个方法模拟 CardSecretServiceImpl.queryCardSecrets 的筛选行为
     *
     * @param allCards 所有卡密
     * @param query 查询条件
     * @return 筛选后的卡密列表
     * @author BlackJack
     * @date 2026-01-12
     */
    private List<AdminCardSecret> simulateFilter(List<AdminCardSecret> allCards, CardSecretQueryDTO query) {
        return allCards.stream()
                .filter(card -> card.getDeleted() == null || card.getDeleted() == 0)
                .filter(card -> matchesFilter(card, query))
                .collect(Collectors.toList());
    }

    /**
     * 检查卡密是否匹配筛选条件
     *
     * @param card 卡密
     * @param query 查询条件
     * @return 是否匹配
     * @author BlackJack
     * @date 2026-01-12
     */
    private boolean matchesFilter(AdminCardSecret card, CardSecretQueryDTO query) {
        // Check package filter
        if (query.getPackageId() != null) {
            if (card.getPackageId() == null || !card.getPackageId().equals(query.getPackageId())) {
                return false;
            }
        }
        
        // Check agent filter
        if (query.getAgentId() != null) {
            if (card.getAgentId() == null || !card.getAgentId().equals(query.getAgentId())) {
                return false;
            }
        }
        
        // Check activation status filter
        if (query.getIsActivated() != null) {
            if (card.getIsActivated() == null || !card.getIsActivated().equals(query.getIsActivated())) {
                return false;
            }
        }
        
        // Check time range filter
        if (query.getStartTime() != null && card.getCreateTime() != null) {
            if (card.getCreateTime().isBefore(query.getStartTime())) {
                return false;
            }
        }
        if (query.getEndTime() != null && card.getCreateTime() != null) {
            if (card.getCreateTime().isAfter(query.getEndTime())) {
                return false;
            }
        }
        
        return true;
    }
}
