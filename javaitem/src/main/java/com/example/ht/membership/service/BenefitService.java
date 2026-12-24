package com.example.ht.membership.service;

import com.example.ht.membership.dto.BenefitDefineDTO;
import com.example.ht.membership.dto.PackageBenefitDTO;

import java.util.List;

/**
 * 权益管理服务接口
 * 提供权益定义的CRUD操作和套餐权益关联查询
 *
 * @author BlackJack
 * @date 2026-01-12
 */
public interface BenefitService {

    /**
     * 获取所有权益列表
     *
     * @return 权益列表
     * @author BlackJack
     * @date 2026-01-12
     */
    List<BenefitDefineDTO> listAllBenefits();

    /**
     * 获取启用状态的权益列表
     *
     * @return 启用状态的权益列表
     * @author BlackJack
     * @date 2026-01-12
     */
    List<BenefitDefineDTO> listEnabledBenefits();

    /**
     * 根据ID获取权益详情
     *
     * @param id 权益ID
     * @return 权益详情
     * @author BlackJack
     * @date 2026-01-12
     */
    BenefitDefineDTO getBenefitById(Long id);

    /**
     * 创建权益
     *
     * @param dto 权益信息
     * @return 创建后的权益（包含ID）
     * @author BlackJack
     * @date 2026-01-12
     */
    BenefitDefineDTO createBenefit(BenefitDefineDTO dto);

    /**
     * 更新权益
     *
     * @param id 权益ID
     * @param dto 权益信息
     * @return 更新后的权益
     * @author BlackJack
     * @date 2026-01-12
     */
    BenefitDefineDTO updateBenefit(Long id, BenefitDefineDTO dto);

    /**
     * 删除权益（逻辑删除）
     *
     * @param id 权益ID
     * @return 是否删除成功
     * @author BlackJack
     * @date 2026-01-12
     */
    boolean deleteBenefit(Long id);

    /**
     * 根据套餐ID查询权益列表
     *
     * @param packageId 套餐ID
     * @return 套餐包含的权益列表
     * @author BlackJack
     * @date 2026-01-12
     */
    List<PackageBenefitDTO> listBenefitsByPackageId(Long packageId);

    /**
     * 检查权益是否被套餐关联
     *
     * @param benefitId 权益ID
     * @return 是否被关联
     * @author BlackJack
     * @date 2026-01-12
     */
    boolean isBenefitLinkedToPackage(Long benefitId);

    /**
     * 获取关联指定权益的套餐数量
     *
     * @param benefitId 权益ID
     * @return 关联的套餐数量
     * @author BlackJack
     * @date 2026-01-12
     */
    int countLinkedPackages(Long benefitId);
}
