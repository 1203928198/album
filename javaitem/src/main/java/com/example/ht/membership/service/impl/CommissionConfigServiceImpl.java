package com.example.ht.membership.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.ErrorCode;
import com.example.ht.exception.BusinessException;
import com.example.ht.membership.dto.CommissionConfigDTO;
import com.example.ht.membership.dto.CommissionConfigVO;
import com.example.ht.membership.dto.PackageCommissionDTO;
import com.example.ht.membership.dto.PackageCommissionVO;
import com.example.ht.membership.entity.CommissionConfig;
import com.example.ht.membership.mapper.CommissionConfigMapper;
import com.example.ht.membership.service.CommissionConfigService;
import com.example.ht.newdata.entity.AdminPackage;
import com.example.ht.newdata.entity.AdminPackageCard;
import com.example.ht.membership.util.AgentPriceUtil;
import com.example.ht.newdata.mapper.AdminPackageCardMapper;
import com.example.ht.newdata.mapper.AdminPackageMapper;
import com.example.ht.newdata.service.SystemConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 返佣配置服务实现类
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CommissionConfigServiceImpl implements CommissionConfigService {

    /** 返佣功能开关配置键 */
    private static final String CONFIG_KEY_COMMISSION_ENABLED = "commission_enabled";

    private final CommissionConfigMapper commissionConfigMapper;
    private final AdminPackageMapper adminPackageMapper;
    private final AdminPackageCardMapper adminPackageCardMapper;
    private final SystemConfigService systemConfigService;

    @Override
    public boolean isCommissionEnabled() {
        String value = systemConfigService.getConfigValueByKey(CONFIG_KEY_COMMISSION_ENABLED);
        return "1".equals(value) || "true".equalsIgnoreCase(value);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void toggleCommissionEnabled(boolean enabled) {
        log.info("切换返佣功能开关: {}", enabled);
        
        // 更新系统配置
        com.example.ht.newdata.entity.SystemConfig config = new com.example.ht.newdata.entity.SystemConfig();
        config.setConfigKey(CONFIG_KEY_COMMISSION_ENABLED);
        config.setConfigValue(enabled ? "1" : "0");
        config.setName("返佣功能开关");
        config.setConfigDesc("控制推荐返佣功能是否启用");
        config.setGroupData(1); // 会员系统配置组
        
        // 尝试更新，如果不存在则创建
        String existingValue = systemConfigService.getConfigValueByKey(CONFIG_KEY_COMMISSION_ENABLED);
        if (existingValue == null) {
            systemConfigService.addSystemConfig(config);
        } else {
            systemConfigService.updateSystemConfig(config);
        }
        
        log.info("返佣功能开关已设置为: {}", enabled);
    }

    @Override
    public CommissionConfigVO getCommissionConfig() {
        CommissionConfigVO vo = new CommissionConfigVO();
        vo.setEnabled(isCommissionEnabled());
        
        // 获取所有启用的会员套餐
        LambdaQueryWrapper<AdminPackage> packageWrapper = new LambdaQueryWrapper<>();
        packageWrapper.eq(AdminPackage::getStatus, AdminPackage.STATUS_ENABLED)
                      .eq(AdminPackage::getDeleted, 0)
                      .orderByAsc(AdminPackage::getLevel);
        List<AdminPackage> packages = adminPackageMapper.selectList(packageWrapper);
        
        // 获取所有返佣配置（会员）
        LambdaQueryWrapper<CommissionConfig> configWrapper = new LambdaQueryWrapper<>();
        configWrapper.eq(CommissionConfig::getConfigType, CommissionConfig.CONFIG_TYPE_MEMBER);
        List<CommissionConfig> configs = commissionConfigMapper.selectList(configWrapper);
        Map<Long, CommissionConfig> configMap = configs.stream()
                .collect(Collectors.toMap(CommissionConfig::getPackageId, c -> c, (a, b) -> a));
        
        // 组装返回数据
        List<PackageCommissionVO> configVOs = new ArrayList<>();
        for (AdminPackage pkg : packages) {
            PackageCommissionVO configVO = new PackageCommissionVO();
            configVO.setPackageId(pkg.getId().longValue());
            configVO.setPackageName(pkg.getPackageName());
            configVO.setPackagePrice(pkg.getPrice());
            
            CommissionConfig config = configMap.get(pkg.getId().longValue());
            if (config != null) {
                configVO.setId(config.getId());
                configVO.setCommissionRate(config.getCommissionRate());
                configVO.setStatus(config.getStatus());
                // 计算预计返佣金额
                configVO.setEstimatedRebate(calculateEstimatedRebate(pkg.getPrice(), config.getCommissionRate()));
            } else {
                configVO.setCommissionRate(BigDecimal.ZERO);
                configVO.setStatus(CommissionConfig.STATUS_DISABLED);
                configVO.setEstimatedRebate(BigDecimal.ZERO);
            }
            
            configVOs.add(configVO);
        }
        
        vo.setConfigs(configVOs);
        return vo;
    }

    @Override
    public CommissionConfig getByPackageId(Long packageId) {
        return commissionConfigMapper.selectByPackageId(packageId);
    }

    @Override
    public List<CommissionConfig> getAllEnabled() {
        return commissionConfigMapper.selectAllEnabled();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createConfig(CommissionConfigDTO dto) {
        log.info("创建返佣配置: packageId={}, rate={}", dto.getPackageId(), dto.getCommissionRate());
        
        // 检查套餐是否存在
        AdminPackage pkg = adminPackageMapper.selectById(dto.getPackageId());
        if (pkg == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "套餐不存在");
        }
        
        // 检查是否已存在配置
        CommissionConfig existing = commissionConfigMapper.selectByPackageId(dto.getPackageId());
        if (existing != null) {
            throw new BusinessException(ErrorCode.CONFLICT, "该套餐已存在返佣配置");
        }
        
        // 创建配置
        CommissionConfig config = new CommissionConfig();
        config.setPackageId(dto.getPackageId());
        config.setCommissionRate(dto.getCommissionRate());
        config.setConfigType(CommissionConfig.CONFIG_TYPE_MEMBER);
        config.setStatus(dto.getStatus() != null ? dto.getStatus() : CommissionConfig.STATUS_ENABLED);
        config.setCreateTime(LocalDateTime.now());
        config.setUpdateTime(LocalDateTime.now());
        
        commissionConfigMapper.insert(config);
        
        // 同步到套餐表
        syncPackageRebateRatio(dto.getPackageId());
        
        log.info("返佣配置创建成功: id={}", config.getId());
        return config.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateConfig(Long id, CommissionConfigDTO dto) {
        log.info("更新返佣配置: id={}, rate={}", id, dto.getCommissionRate());
        
        CommissionConfig config = commissionConfigMapper.selectById(id);
        if (config == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "返佣配置不存在");
        }
        
        config.setCommissionRate(dto.getCommissionRate());
        if (dto.getStatus() != null) {
            config.setStatus(dto.getStatus());
        }
        config.setUpdateTime(LocalDateTime.now());
        
        commissionConfigMapper.updateById(config);
        
        // 同步到套餐表
        syncPackageRebateRatio(config.getPackageId());
        
        log.info("返佣配置更新成功: id={}", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchUpdateConfig(List<PackageCommissionDTO> configs) {
        log.info("批量更新返佣配置: count={}", configs.size());
        
        for (PackageCommissionDTO dto : configs) {
            CommissionConfig existing = commissionConfigMapper.selectByPackageId(dto.getPackageId());
            
            if (existing != null) {
                // 更新现有配置
                existing.setCommissionRate(dto.getCommissionRate());
                if (dto.getStatus() != null) {
                    existing.setStatus(dto.getStatus());
                }
                existing.setUpdateTime(LocalDateTime.now());
                commissionConfigMapper.updateById(existing);
            } else {
                // 创建新配置
                CommissionConfig config = new CommissionConfig();
                config.setPackageId(dto.getPackageId());
                config.setCommissionRate(dto.getCommissionRate());
                config.setConfigType(CommissionConfig.CONFIG_TYPE_MEMBER);
                config.setStatus(dto.getStatus() != null ? dto.getStatus() : CommissionConfig.STATUS_ENABLED);
                config.setCreateTime(LocalDateTime.now());
                config.setUpdateTime(LocalDateTime.now());
                commissionConfigMapper.insert(config);
            }
            
            // 同步到套餐表
            syncPackageRebateRatio(dto.getPackageId());
        }
        
        log.info("批量更新返佣配置完成");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteConfig(Long id) {
        log.info("删除返佣配置: id={}", id);
        
        CommissionConfig config = commissionConfigMapper.selectById(id);
        if (config == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "返佣配置不存在");
        }
        
        Long packageId = config.getPackageId();
        commissionConfigMapper.deleteById(id);
        
        // 清除套餐表中的返佣比例
        clearPackageRebateRatio(packageId);
        
        log.info("返佣配置删除成功: id={}", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteByPackageId(Long packageId) {
        log.info("根据套餐ID删除返佣配置: packageId={}", packageId);
        
        LambdaQueryWrapper<CommissionConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CommissionConfig::getPackageId, packageId)
               .eq(CommissionConfig::getConfigType, CommissionConfig.CONFIG_TYPE_MEMBER);
        commissionConfigMapper.delete(wrapper);
        
        // 清除套餐表中的返佣比例
        clearPackageRebateRatio(packageId);
        
        log.info("返佣配置删除成功: packageId={}", packageId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void syncPackageRebateRatio(Long packageId) {
        log.debug("同步套餐返佣比例: packageId={}", packageId);
        
        AdminPackage pkg = adminPackageMapper.selectById(packageId);
        if (pkg == null) {
            log.warn("套餐不存在，跳过同步: packageId={}", packageId);
            return;
        }
        
        CommissionConfig config = commissionConfigMapper.selectByPackageId(packageId);
        if (config != null && config.getStatus() == CommissionConfig.STATUS_ENABLED) {
            // 设置返佣比例（百分比形式，如10 = 10%）
            pkg.setRebateRatio(config.getCommissionRate());
            // 计算预计返佣金额
            pkg.setEstimatedRebate(calculateEstimatedRebate(pkg.getPrice(), config.getCommissionRate()));
        } else {
            pkg.setRebateRatio(BigDecimal.ZERO);
            pkg.setEstimatedRebate(BigDecimal.ZERO);
        }
        
        adminPackageMapper.updateById(pkg);
        log.debug("套餐返佣比例同步完成: packageId={}, rebateRatio={}", packageId, pkg.getRebateRatio());
    }

    /**
     * 清除套餐表中的返佣比例
     *
     * @param packageId 套餐ID
     * @author BlackJack
     * @date 2026-01-12
     */
    private void clearPackageRebateRatio(Long packageId) {
        AdminPackage pkg = adminPackageMapper.selectById(packageId);
        if (pkg != null) {
            pkg.setRebateRatio(BigDecimal.ZERO);
            pkg.setEstimatedRebate(BigDecimal.ZERO);
            adminPackageMapper.updateById(pkg);
        }
    }

    /**
     * 计算预计返佣金额
     *
     * @param price 套餐价格
     * @param commissionRate 返佣比例（百分比）
     * @return 预计返佣金额
     * @author BlackJack
     * @date 2026-01-12
     */
    private BigDecimal calculateEstimatedRebate(BigDecimal price, BigDecimal commissionRate) {
        if (price == null || commissionRate == null) {
            return BigDecimal.ZERO;
        }
        return price.multiply(commissionRate)
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    @Override
    public CommissionConfigVO getAgentCommissionConfig() {
        CommissionConfigVO vo = new CommissionConfigVO();
        vo.setEnabled(isCommissionEnabled());

        // 查询所有代理商套餐（含禁用的也展示）
        LambdaQueryWrapper<AdminPackageCard> packageWrapper = new LambdaQueryWrapper<>();
        packageWrapper.eq(AdminPackageCard::getDeleted, 0)
                      .orderByAsc(AdminPackageCard::getSortOrder);
        List<AdminPackageCard> packages = adminPackageCardMapper.selectList(packageWrapper);

        // 查询代理商返佣配置
        LambdaQueryWrapper<CommissionConfig> configWrapper = new LambdaQueryWrapper<>();
        configWrapper.eq(CommissionConfig::getConfigType, CommissionConfig.CONFIG_TYPE_AGENT);
        List<CommissionConfig> configs = commissionConfigMapper.selectList(configWrapper);
        Map<Long, CommissionConfig> configMap = configs.stream()
                .collect(Collectors.toMap(CommissionConfig::getPackageId, c -> c, (a, b) -> a));

        List<PackageCommissionVO> configVOs = new ArrayList<>();
        for (AdminPackageCard pkg : packages) {
            PackageCommissionVO configVO = new PackageCommissionVO();
            configVO.setPackageId(pkg.getId());
            configVO.setPackageName(pkg.getPackageName());
            BigDecimal salePrice = AgentPriceUtil.activityPriceOrZero(pkg);
            configVO.setPackagePrice(salePrice);

            CommissionConfig config = configMap.get(pkg.getId());
            if (config != null) {
                configVO.setId(config.getId());
                configVO.setCommissionRate(config.getCommissionRate());
                configVO.setStatus(config.getStatus());
                configVO.setEstimatedRebate(calculateEstimatedRebate(salePrice, config.getCommissionRate()));
            } else {
                configVO.setCommissionRate(BigDecimal.ZERO);
                configVO.setStatus(CommissionConfig.STATUS_DISABLED);
                configVO.setEstimatedRebate(BigDecimal.ZERO);
            }
            configVOs.add(configVO);
        }

        vo.setConfigs(configVOs);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchUpdateAgentConfig(List<PackageCommissionDTO> configs) {
        log.info("批量更新代理商返佣配置: count={}", configs.size());

        for (PackageCommissionDTO dto : configs) {
            CommissionConfig existing = commissionConfigMapper.selectByPackageIdAndType(
                    dto.getPackageId(), CommissionConfig.CONFIG_TYPE_AGENT);
            if (existing != null) {
                existing.setCommissionRate(dto.getCommissionRate());
                if (dto.getStatus() != null) existing.setStatus(dto.getStatus());
                existing.setUpdateTime(LocalDateTime.now());
                commissionConfigMapper.updateById(existing);
            } else {
                CommissionConfig config = new CommissionConfig();
                config.setPackageId(dto.getPackageId());
                config.setCommissionRate(dto.getCommissionRate());
                config.setConfigType(CommissionConfig.CONFIG_TYPE_AGENT);
                config.setStatus(dto.getStatus() != null ? dto.getStatus() : CommissionConfig.STATUS_ENABLED);
                config.setCreateTime(LocalDateTime.now());
                config.setUpdateTime(LocalDateTime.now());
                commissionConfigMapper.insert(config);
            }
            // 反向同步到 admin_package_card 表
            AdminPackageCard pkg = adminPackageCardMapper.selectById(dto.getPackageId());
            if (pkg != null) {
                pkg.setRebateRatio(dto.getCommissionRate());
                BigDecimal salePrice = AgentPriceUtil.activityPriceOrZero(pkg);
                pkg.setEstimatedRebate(calculateEstimatedRebate(salePrice, dto.getCommissionRate()));
                adminPackageCardMapper.updateById(pkg);
            }
        }

        log.info("批量更新代理商返佣配置完成");
    }

    @Override
    public CommissionConfig getByPackageIdAndType(Long packageId, Integer configType) {
        return commissionConfigMapper.selectByPackageIdAndType(packageId, configType);
    }
}
