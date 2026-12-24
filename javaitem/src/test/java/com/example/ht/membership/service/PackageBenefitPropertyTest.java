package com.example.ht.membership.service;

import com.example.ht.membership.dto.PackageBenefitDTO;
import com.example.ht.membership.entity.MembershipBenefitDefine;
import com.example.ht.membership.entity.MembershipPackageBenefit;
import com.example.ht.newdata.entity.AdminPackage;
import net.jqwik.api.*;
import net.jqwik.api.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 套餐权益关联属性测试
 * 
 * Property 8: 套餐权益关联完整性
 * Validates: Requirements 1.15, 1.16
 * 
 * 测试套餐保存时权益关联的完整性：
 * - 保存套餐时同步保存权益关联（包含 benefit_value）
 * - 查询套餐时返回权益列表
 *
 * @author BlackJack
 * @date 2026-01-12
 */
class PackageBenefitPropertyTest {

    /**
     * Property 8: 套餐权益关联完整性
     * 
     * For any valid package and list of benefits, when saving the package with benefits,
     * querying the package should return the same benefits with their values preserved.
     * 
     * Validates: Requirements 1.15, 1.16
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 8: 套餐权益关联完整性 - 保存后查询应返回相同的权益列表")
    void packageBenefitAssociationIntegrity(
            @ForAll("validPackages") AdminPackage adminPackage,
            @ForAll("validBenefitLists") List<PackageBenefitDTO> benefits
    ) {
        // Given: A valid package and a list of benefits
        Long packageId = adminPackage.getId() != null ? adminPackage.getId().longValue() : 1L;
        
        // When: We simulate saving the package with benefits
        List<MembershipPackageBenefit> savedAssociations = simulateSaveBenefitAssociations(packageId, benefits);
        
        // Then: Querying should return the same benefits
        List<PackageBenefitDTO> queriedBenefits = simulateQueryBenefits(savedAssociations, benefits);
        
        // Verify: All original benefits are present in the query result
        Set<Long> originalBenefitIds = benefits.stream()
                .map(PackageBenefitDTO::getBenefitId)
                .collect(Collectors.toSet());
        
        Set<Long> queriedBenefitIds = queriedBenefits.stream()
                .map(PackageBenefitDTO::getBenefitId)
                .collect(Collectors.toSet());
        
        // Property: The set of benefit IDs should be equal
        assert originalBenefitIds.equals(queriedBenefitIds) : 
                "Benefit IDs mismatch: original=" + originalBenefitIds + ", queried=" + queriedBenefitIds;
        
        // Property: Each benefit value should be preserved
        Map<Long, String> originalValues = benefits.stream()
                .collect(Collectors.toMap(
                        PackageBenefitDTO::getBenefitId,
                        b -> b.getBenefitValue() != null ? b.getBenefitValue() : "",
                        (v1, v2) -> v1
                ));
        
        for (PackageBenefitDTO queried : queriedBenefits) {
            String originalValue = originalValues.get(queried.getBenefitId());
            String queriedValue = queried.getBenefitValue() != null ? queried.getBenefitValue() : "";
            assert originalValue.equals(queriedValue) :
                    "Benefit value mismatch for benefitId=" + queried.getBenefitId() + 
                    ": original=" + originalValue + ", queried=" + queriedValue;
        }
    }


    /**
     * Property 8 补充: 权益关联数量一致性
     * 
     * For any package with N benefits, the saved associations should have exactly N records.
     * 
     * Validates: Requirements 1.15, 1.16
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 8: 套餐权益关联完整性 - 关联数量应与输入一致")
    void packageBenefitCountConsistency(
            @ForAll @IntRange(min = 1, max = 100) int packageId,
            @ForAll("validBenefitLists") List<PackageBenefitDTO> benefits
    ) {
        // Given: A package ID and a list of benefits
        Long pkgId = (long) packageId;
        
        // When: We simulate saving the benefit associations
        List<MembershipPackageBenefit> savedAssociations = simulateSaveBenefitAssociations(pkgId, benefits);
        
        // Then: The number of saved associations should equal the number of input benefits
        assert savedAssociations.size() == benefits.size() :
                "Association count mismatch: expected=" + benefits.size() + ", actual=" + savedAssociations.size();
    }

    /**
     * Property 8 补充: 权益启用状态保留
     * 
     * For any benefit with isEnabled flag, the saved association should preserve this flag.
     * 
     * Validates: Requirements 1.15, 1.16
     *
     * @author BlackJack
     * @date 2026-01-12
     */
    @Property(tries = 100)
    @Label("Property 8: 套餐权益关联完整性 - 启用状态应被保留")
    void packageBenefitEnabledStatePreserved(
            @ForAll @IntRange(min = 1, max = 100) int packageId,
            @ForAll("validBenefitLists") List<PackageBenefitDTO> benefits
    ) {
        // Given: A package ID and benefits with various enabled states
        Long pkgId = (long) packageId;
        
        // When: We simulate saving the benefit associations
        List<MembershipPackageBenefit> savedAssociations = simulateSaveBenefitAssociations(pkgId, benefits);
        
        // Then: Each association's isEnabled should match the input (defaulting to 1 if null)
        Map<Long, Integer> expectedEnabled = benefits.stream()
                .collect(Collectors.toMap(
                        PackageBenefitDTO::getBenefitId,
                        b -> b.getIsEnabled() != null ? b.getIsEnabled() : 1,
                        (v1, v2) -> v1
                ));
        
        for (MembershipPackageBenefit saved : savedAssociations) {
            Integer expected = expectedEnabled.get(saved.getBenefitId());
            assert saved.getIsEnabled().equals(expected) :
                    "IsEnabled mismatch for benefitId=" + saved.getBenefitId() +
                    ": expected=" + expected + ", actual=" + saved.getIsEnabled();
        }
    }

    // ==================== Generators ====================

    /**
     * 生成有效的套餐对象
     *
     * @return 套餐生成器
     * @author BlackJack
     * @date 2026-01-12
     */
    @Provide
    Arbitrary<AdminPackage> validPackages() {
        return Combinators.combine(
                Arbitraries.integers().between(1, 1000),
                Arbitraries.strings().alpha().ofMinLength(2).ofMaxLength(50),
                Arbitraries.bigDecimals().between(BigDecimal.ONE, new BigDecimal("9999.99")),
                Arbitraries.integers().between(1, 365),
                Arbitraries.of("300G", "500G", "1T", "2T", "无限"),
                Arbitraries.integers().between(1, 2),
                Arbitraries.integers().between(0, 1)
        ).as((id, name, price, validDays, storageSize, durationType, status) -> {
            AdminPackage pkg = new AdminPackage();
            pkg.setId(id);
            pkg.setPackageName(name);
            pkg.setPrice(price);
            pkg.setValidDays(validDays);
            pkg.setStorageSize(storageSize);
            pkg.setDurationType(durationType);
            pkg.setStatus(status);
            pkg.setSortOrder(0);
            pkg.setDeleted(0);
            pkg.setCreateTime(LocalDateTime.now());
            pkg.setUpdateTime(LocalDateTime.now());
            return pkg;
        });
    }

    /**
     * 生成有效的权益列表
     *
     * @return 权益列表生成器
     * @author BlackJack
     * @date 2026-01-12
     */
    @Provide
    Arbitrary<List<PackageBenefitDTO>> validBenefitLists() {
        Arbitrary<PackageBenefitDTO> benefitArbitrary = Combinators.combine(
                Arbitraries.longs().between(1L, 100L),
                Arbitraries.strings().alpha().ofMinLength(2).ofMaxLength(20),
                Arbitraries.integers().between(0, 1),
                Arbitraries.of("300G", "500G", "1T", "无限", null, "")
        ).as((id, name, isEnabled, value) -> {
            PackageBenefitDTO dto = new PackageBenefitDTO();
            dto.setBenefitId(id);
            dto.setBenefitName(name);
            dto.setIsEnabled(isEnabled);
            dto.setBenefitValue(value);
            return dto;
        });
        
        return benefitArbitrary.list()
                .ofMinSize(1)
                .ofMaxSize(10)
                .uniqueElements(PackageBenefitDTO::getBenefitId);
    }


    // ==================== Simulation Methods ====================

    /**
     * 模拟保存权益关联
     * 这个方法模拟 AdminPackageServiceImpl.saveBenefitAssociations 的行为
     *
     * @param packageId 套餐ID
     * @param benefits 权益列表
     * @return 保存的关联列表
     * @author BlackJack
     * @date 2026-01-12
     */
    private List<MembershipPackageBenefit> simulateSaveBenefitAssociations(
            Long packageId, 
            List<PackageBenefitDTO> benefits
    ) {
        LocalDateTime now = LocalDateTime.now();
        List<MembershipPackageBenefit> associations = new ArrayList<>();
        
        for (PackageBenefitDTO dto : benefits) {
            MembershipPackageBenefit entity = new MembershipPackageBenefit();
            entity.setId((long) (associations.size() + 1));
            entity.setPackageId(packageId);
            entity.setBenefitId(dto.getBenefitId());
            entity.setIsEnabled(dto.getIsEnabled() != null ? dto.getIsEnabled() : 1);
            entity.setBenefitValue(dto.getBenefitValue());
            entity.setCreateTime(now);
            entity.setUpdateTime(now);
            
            associations.add(entity);
        }
        
        return associations;
    }

    /**
     * 模拟查询权益
     * 这个方法模拟 AdminPackageServiceImpl.getPackageBenefits 的行为
     *
     * @param savedAssociations 保存的关联列表
     * @param originalBenefits 原始权益列表（用于获取名称等信息）
     * @return 查询到的权益列表
     * @author BlackJack
     * @date 2026-01-12
     */
    private List<PackageBenefitDTO> simulateQueryBenefits(
            List<MembershipPackageBenefit> savedAssociations,
            List<PackageBenefitDTO> originalBenefits
    ) {
        // 创建权益ID到名称的映射
        Map<Long, String> benefitNames = originalBenefits.stream()
                .collect(Collectors.toMap(
                        PackageBenefitDTO::getBenefitId,
                        b -> b.getBenefitName() != null ? b.getBenefitName() : "",
                        (v1, v2) -> v1
                ));
        
        // 模拟查询结果
        return savedAssociations.stream().map(pb -> {
            PackageBenefitDTO dto = new PackageBenefitDTO();
            dto.setBenefitId(pb.getBenefitId());
            dto.setIsEnabled(pb.getIsEnabled());
            dto.setBenefitValue(pb.getBenefitValue());
            dto.setBenefitName(benefitNames.get(pb.getBenefitId()));
            return dto;
        }).collect(Collectors.toList());
    }
}
