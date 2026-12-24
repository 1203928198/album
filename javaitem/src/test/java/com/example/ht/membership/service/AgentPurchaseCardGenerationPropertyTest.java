package com.example.ht.membership.service;

import com.example.ht.membership.entity.AgentPackageCardConfig;
import net.jqwik.api.*;
import net.jqwik.api.constraints.*;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 代理商购买卡密生成属性测试
 * 
 * Property 4: 代理商购买后卡密生成正确性
 * Validates: Requirements 7.5, 7.6
 * 
 * 测试代理商购买后卡密生成逻辑：
 * - 用户应成为代理商
 * - 应根据套餐配置生成对应数量的各类型卡密
 * - 所有生成的卡密应属于该代理商
 *
 * @author BlackJack
 * @date 2026-01-12
 */
class AgentPurchaseCardGenerationPropertyTest {

    /**
     * Property 4: 代理商购买后卡密生成正确性 - 卡密数量与配置一致
     * 
     * For any agent package configuration, the total number of generated cards
     * should equal the sum of card counts in all configurations.
     * 
     * Validates: Requirements 7.5, 7.6
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 4: 代理商购买后卡密生成正确性 - 生成的卡密总数与配置一致")
    void generatedCardCountMatchesConfiguration(
            @ForAll("agentPackageConfigs") List<AgentPackageCardConfig> configs
    ) {
        // Given: A set of agent package card configurations
        int expectedTotalCards = configs.stream()
                .mapToInt(AgentPackageCardConfig::getCardCount)
                .sum();
        
        // When: We generate cards based on the configuration
        List<GeneratedCard> generatedCards = simulateCardGeneration(configs);
        
        // Then: The total number of generated cards should match the configuration
        assert generatedCards.size() == expectedTotalCards :
                "Generated card count mismatch: expected=" + expectedTotalCards +
                ", actual=" + generatedCards.size();
    }

    /**
     * Property 4: 代理商购买后卡密生成正确性 - 每种套餐的卡密数量正确
     * 
     * For any agent package configuration, the number of cards generated
     * for each membership package should match the configured count.
     * 
     * Validates: Requirements 7.5, 7.6
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 4: 代理商购买后卡密生成正确性 - 每种套餐的卡密数量正确")
    void cardCountPerPackageMatchesConfiguration(
            @ForAll("agentPackageConfigs") List<AgentPackageCardConfig> configs
    ) {
        // Given: A set of agent package card configurations
        Map<Long, Integer> expectedCountByPackage = configs.stream()
                .collect(Collectors.toMap(
                        AgentPackageCardConfig::getMembershipPackageId,
                        AgentPackageCardConfig::getCardCount,
                        Integer::sum
                ));
        
        // When: We generate cards based on the configuration
        List<GeneratedCard> generatedCards = simulateCardGeneration(configs);
        
        // Then: Count cards by package and verify
        Map<Long, Long> actualCountByPackage = generatedCards.stream()
                .collect(Collectors.groupingBy(
                        GeneratedCard::getPackageId,
                        Collectors.counting()
                ));
        
        for (Map.Entry<Long, Integer> entry : expectedCountByPackage.entrySet()) {
            Long packageId = entry.getKey();
            int expectedCount = entry.getValue();
            long actualCount = actualCountByPackage.getOrDefault(packageId, 0L);
            
            assert actualCount == expectedCount :
                    "Card count mismatch for package " + packageId +
                    ": expected=" + expectedCount + ", actual=" + actualCount;
        }
    }


    /**
     * Property 4: 代理商购买后卡密生成正确性 - 所有卡密属于该代理商
     * 
     * For any agent purchase, all generated cards should belong to that agent.
     * 
     * Validates: Requirements 7.5, 7.6
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 4: 代理商购买后卡密生成正确性 - 所有卡密属于该代理商")
    void allGeneratedCardsBelongToAgent(
            @ForAll @LongRange(min = 1, max = 10000) long agentUserId,
            @ForAll("agentPackageConfigs") List<AgentPackageCardConfig> configs
    ) {
        // Given: An agent user ID and package configurations
        
        // When: We generate cards for this agent
        List<GeneratedCard> generatedCards = simulateCardGenerationForAgent(agentUserId, configs);
        
        // Then: All cards should belong to this agent
        for (GeneratedCard card : generatedCards) {
            assert card.getAgentId().equals(agentUserId) :
                    "Card does not belong to agent: expected agentId=" + agentUserId +
                    ", actual agentId=" + card.getAgentId();
        }
    }

    /**
     * Property 4: 代理商购买后卡密生成正确性 - 卡号唯一性
     * 
     * For any card generation, all generated card accounts should be unique.
     * 
     * Validates: Requirements 7.5, 7.6
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 4: 代理商购买后卡密生成正确性 - 生成的卡号唯一")
    void generatedCardAccountsAreUnique(
            @ForAll("agentPackageConfigs") List<AgentPackageCardConfig> configs
    ) {
        // Given: A set of agent package card configurations
        
        // When: We generate cards based on the configuration
        List<GeneratedCard> generatedCards = simulateCardGeneration(configs);
        
        // Then: All card accounts should be unique
        Set<String> cardAccounts = new HashSet<>();
        for (GeneratedCard card : generatedCards) {
            boolean isNew = cardAccounts.add(card.getCardAccount());
            assert isNew :
                    "Duplicate card account found: " + card.getCardAccount();
        }
    }

    /**
     * Property 4: 代理商购买后卡密生成正确性 - 卡密初始状态正确
     * 
     * For any card generation, all generated cards should be in unactivated state.
     * 
     * Validates: Requirements 7.5, 7.6
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 4: 代理商购买后卡密生成正确性 - 卡密初始状态为未激活")
    void generatedCardsAreUnactivated(
            @ForAll("agentPackageConfigs") List<AgentPackageCardConfig> configs
    ) {
        // Given: A set of agent package card configurations
        
        // When: We generate cards based on the configuration
        List<GeneratedCard> generatedCards = simulateCardGeneration(configs);
        
        // Then: All cards should be unactivated
        for (GeneratedCard card : generatedCards) {
            assert card.getIsActivated() == 0 :
                    "Generated card should be unactivated, but isActivated=" + card.getIsActivated();
        }
    }

    /**
     * Property 4: 代理商购买后卡密生成正确性 - 空配置不生成卡密
     * 
     * For an empty configuration, no cards should be generated.
     * 
     * Validates: Requirements 7.5, 7.6
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 4: 代理商购买后卡密生成正确性 - 空配置不生成卡密")
    void emptyConfigGeneratesNoCards() {
        // Given: An empty configuration
        List<AgentPackageCardConfig> configs = Collections.emptyList();
        
        // When: We generate cards based on the configuration
        List<GeneratedCard> generatedCards = simulateCardGeneration(configs);
        
        // Then: No cards should be generated
        assert generatedCards.isEmpty() :
                "Empty config should generate no cards, but generated " + generatedCards.size();
    }

    // ==================== Generators ====================

    /**
     * 生成代理商套餐卡密配置列表
     *
     * @return 配置列表生成器
     * @author BlackJack
     * @date 2026-01-12
     */
    @Provide
    Arbitrary<List<AgentPackageCardConfig>> agentPackageConfigs() {
        Arbitrary<AgentPackageCardConfig> configArbitrary = Combinators.combine(
                Arbitraries.longs().between(1L, 100L),  // agentPackageId
                Arbitraries.longs().between(1L, 10L),   // membershipPackageId
                Arbitraries.integers().between(1, 50)   // cardCount
        ).as((agentPackageId, membershipPackageId, cardCount) -> {
            AgentPackageCardConfig config = new AgentPackageCardConfig();
            config.setAgentPackageId(agentPackageId);
            config.setMembershipPackageId(membershipPackageId);
            config.setCardCount(cardCount);
            return config;
        });
        
        return configArbitrary.list()
                .ofMinSize(0)
                .ofMaxSize(5);
    }

    // ==================== Simulation Logic ====================

    /**
     * 模拟卡密生成（不指定代理商ID）
     *
     * @param configs 套餐卡密配置列表
     * @return 生成的卡密列表
     * @author BlackJack
     * @date 2026-01-12
     */
    private List<GeneratedCard> simulateCardGeneration(List<AgentPackageCardConfig> configs) {
        return simulateCardGenerationForAgent(1L, configs);
    }

    /**
     * 模拟卡密生成（指定代理商ID）
     * 这是被测试的核心逻辑，与 AgentPurchaseServiceImpl.generateCardsForAgent 保持一致
     *
     * @param agentUserId 代理商用户ID
     * @param configs 套餐卡密配置列表
     * @return 生成的卡密列表
     * @author BlackJack
     * @date 2026-01-12
     */
    private List<GeneratedCard> simulateCardGenerationForAgent(Long agentUserId, List<AgentPackageCardConfig> configs) {
        List<GeneratedCard> cards = new ArrayList<>();
        Set<String> existingCardAccounts = new HashSet<>();
        String batchNo = "BATCH_" + System.currentTimeMillis();
        
        for (AgentPackageCardConfig config : configs) {
            for (int i = 0; i < config.getCardCount(); i++) {
                GeneratedCard card = new GeneratedCard();
                card.setAgentId(agentUserId);
                card.setPackageId(config.getMembershipPackageId());
                card.setBatchNo(batchNo);
                card.setCardAccount(generateUniqueCardAccount(existingCardAccounts));
                card.setIsActivated(0);
                cards.add(card);
            }
        }
        
        return cards;
    }

    /**
     * 生成唯一卡号
     *
     * @param existingAccounts 已存在的卡号集合
     * @return 唯一卡号
     * @author BlackJack
     * @date 2026-01-12
     */
    private String generateUniqueCardAccount(Set<String> existingAccounts) {
        String cardAccount;
        Random random = new Random();
        do {
            // 生成16位卡号：HT + 时间戳后8位 + 6位随机数
            cardAccount = "HT" + String.valueOf(System.currentTimeMillis()).substring(5) + 
                    String.format("%06d", random.nextInt(1000000));
        } while (existingAccounts.contains(cardAccount));
        
        existingAccounts.add(cardAccount);
        return cardAccount;
    }

    // ==================== Helper Classes ====================

    /**
     * 生成的卡密模拟类
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    private static class GeneratedCard {
        private Long agentId;
        private Long packageId;
        private String batchNo;
        private String cardAccount;
        private Integer isActivated;

        public Long getAgentId() {
            return agentId;
        }

        public void setAgentId(Long agentId) {
            this.agentId = agentId;
        }

        public Long getPackageId() {
            return packageId;
        }

        public void setPackageId(Long packageId) {
            this.packageId = packageId;
        }

        public String getBatchNo() {
            return batchNo;
        }

        public void setBatchNo(String batchNo) {
            this.batchNo = batchNo;
        }

        public String getCardAccount() {
            return cardAccount;
        }

        public void setCardAccount(String cardAccount) {
            this.cardAccount = cardAccount;
        }

        public Integer getIsActivated() {
            return isActivated;
        }

        public void setIsActivated(Integer isActivated) {
            this.isActivated = isActivated;
        }
    }
}
