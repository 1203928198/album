package com.example.ht.membership.service;

import com.example.ht.membership.dto.CommissionConfigDTO;
import com.example.ht.membership.dto.CommissionConfigVO;
import com.example.ht.membership.dto.PackageCommissionDTO;
import com.example.ht.membership.entity.CommissionConfig;

import java.util.List;

/**
 * 返佣配置服务接口
 * 管理会员套餐的返佣比例配置
 *
 * @author BlackJack
 * @date 2026-01-12
 */
public interface CommissionConfigService {

    /**
     * 获取返佣功能状态
     *
     * @return true-启用，false-禁用
     * @author BlackJack
     * @date 2026-01-12
     */
    boolean isCommissionEnabled();

    /**
     * 切换返佣功能开关
     *
     * @param enabled 是否启用
     * @author BlackJack
     * @date 2026-01-12
     */
    void toggleCommissionEnabled(boolean enabled);

    /**
     * 获取所有返佣配置（包含套餐信息）
     *
     * @return 返佣配置列表
     * @author BlackJack
     * @date 2026-01-12
     */
    CommissionConfigVO getCommissionConfig();

    /**
     * 获取指定套餐的返佣配置
     *
     * @param packageId 套餐ID
     * @return 返佣配置
     * @author BlackJack
     * @date 2026-01-12
     */
    CommissionConfig getByPackageId(Long packageId);

    /**
     * 获取所有启用的返佣配置
     *
     * @return 启用的返佣配置列表
     * @author BlackJack
     * @date 2026-01-12
     */
    List<CommissionConfig> getAllEnabled();

    /**
     * 创建返佣配置
     *
     * @param dto 返佣配置信息
     * @return 创建的配置ID
     * @author BlackJack
     * @date 2026-01-12
     */
    Long createConfig(CommissionConfigDTO dto);

    /**
     * 更新返佣配置
     *
     * @param id 配置ID
     * @param dto 返佣配置信息
     * @author BlackJack
     * @date 2026-01-12
     */
    void updateConfig(Long id, CommissionConfigDTO dto);

    /**
     * 批量更新返佣配置
     *
     * @param configs 返佣配置列表
     * @author BlackJack
     * @date 2026-01-12
     */
    void batchUpdateConfig(List<PackageCommissionDTO> configs);

    /**
     * 删除返佣配置
     *
     * @param id 配置ID
     * @author BlackJack
     * @date 2026-01-12
     */
    void deleteConfig(Long id);

    /**
     * 根据套餐ID删除返佣配置
     *
     * @param packageId 套餐ID
     * @author BlackJack
     * @date 2026-01-12
     */
    void deleteByPackageId(Long packageId);

    /**
     * 同步套餐的返佣比例到admin_package表
     * 当返佣配置更新时，同步更新套餐表中的rebate_ratio和estimated_rebate字段
     *
     * @param packageId 套餐ID
     * @author BlackJack
     * @date 2026-01-12
     */
    void syncPackageRebateRatio(Long packageId);

    /**
     * 获取代理商返佣配置（包含套餐信息）
     */
    CommissionConfigVO getAgentCommissionConfig();

    /**
     * 批量更新代理商返佣配置
     */
    void batchUpdateAgentConfig(List<PackageCommissionDTO> configs);

    /**
     * 根据套餐ID和配置类型查询返佣配置
     */
    CommissionConfig getByPackageIdAndType(Long packageId, Integer configType);
}
