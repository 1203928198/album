package com.example.ht.membership.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.common.ErrorCode;
import com.example.ht.common.PageResult;
import com.example.ht.exception.BusinessException;
import com.example.ht.membership.dto.*;
import com.example.ht.membership.entity.AgentPackageCardConfig;
import com.example.ht.membership.entity.CommissionConfig;
import com.example.ht.membership.mapper.AgentPackageCardConfigMapper;
import com.example.ht.membership.mapper.CommissionConfigMapper;
import com.example.ht.membership.service.AgentPackageService;
import com.example.ht.newdata.entity.AdminPackage;
import com.example.ht.newdata.entity.AdminPackageCard;
import com.example.ht.newdata.mapper.AdminPackageCardMapper;
import com.example.ht.newdata.mapper.AdminPackageMapper;
import com.example.ht.newdata.mapper.AdminCardSecretMapper;
import com.example.ht.newdata.entity.AdminCardSecret;
import com.example.ht.newdata.service.SystemConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 代理商套餐管理服务实现类
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentPackageServiceImpl implements AgentPackageService {

    /** 代理商功能开关配置键 */
    private static final String CONFIG_KEY_AGENT_ENABLED = "agent_enabled";

    private final AdminPackageCardMapper adminPackageCardMapper;
    private final AgentPackageCardConfigMapper agentPackageCardConfigMapper;
    private final AdminPackageMapper adminPackageMapper;
    private final AdminCardSecretMapper adminCardSecretMapper;
    private final SystemConfigService systemConfigService;
    private final CommissionConfigMapper commissionConfigMapper;


    /**
     * 分页查询代理商套餐列表
     *
     * @param page 页码
     * @param pageSize 每页数量
     * @param status 状态（可选）
     * @param keyword 关键词（可选，搜索套餐名称）
     * @return 分页结果
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public PageResult<AgentPackageVO> listAgentPackages(Integer page, Integer pageSize, Integer status, String keyword) {
        log.info("分页查询代理商套餐列表, page: {}, pageSize: {}, status: {}, keyword: {}", page, pageSize, status, keyword);

        LambdaQueryWrapper<AdminPackageCard> wrapper = new LambdaQueryWrapper<>();
        
        // 状态筛选
        if (status != null) {
            wrapper.eq(AdminPackageCard::getStatus, status);
        }
        
        // 关键词搜索
        if (StringUtils.hasText(keyword)) {
            wrapper.like(AdminPackageCard::getPackageName, keyword);
        }
        
        // 排序
        wrapper.orderByAsc(AdminPackageCard::getSortOrder)
               .orderByDesc(AdminPackageCard::getCreateTime);

        IPage<AdminPackageCard> pageResult = adminPackageCardMapper.selectPage(
                new Page<>(page, pageSize), wrapper);

        List<AgentPackageVO> voList = pageResult.getRecords().stream()
                .map(this::convertToVO)
                .collect(Collectors.toList());

        return new PageResult<>(voList, pageResult.getTotal(), pageResult.getSize(), pageResult.getCurrent());
    }

    /**
     * 获取所有启用状态的代理商套餐列表
     *
     * @return 启用状态的代理商套餐列表
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public List<AgentPackageVO> listEnabledAgentPackages() {
        log.info("获取所有启用状态的代理商套餐列表");

        LambdaQueryWrapper<AdminPackageCard> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AdminPackageCard::getStatus, AdminPackageCard.STATUS_ENABLED)
               .orderByAsc(AdminPackageCard::getSortOrder)
               .orderByDesc(AdminPackageCard::getCreateTime);

        List<AdminPackageCard> entities = adminPackageCardMapper.selectList(wrapper);
        return entities.stream()
                .map(this::convertToVO)
                .collect(Collectors.toList());
    }

    /**
     * 根据ID获取代理商套餐详情
     *
     * @param id 套餐ID
     * @return 套餐详情
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public AgentPackageVO getAgentPackageById(Long id) {
        log.info("获取代理商套餐详情, id: {}", id);

        AdminPackageCard entity = adminPackageCardMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "代理商套餐不存在");
        }

        return convertToVO(entity);
    }


    /**
     * 创建代理商套餐
     *
     * @param dto 创建参数
     * @return 创建后的套餐（包含ID）
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public AgentPackageVO createAgentPackage(AgentPackageCreateDTO dto) {
        log.info("创建代理商套餐: {}", dto.getPackageName());

        // 检查套餐名称是否重复
        LambdaQueryWrapper<AdminPackageCard> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AdminPackageCard::getPackageName, dto.getPackageName());
        if (adminPackageCardMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "套餐名称已存在");
        }

        // 创建套餐实体
        AdminPackageCard entity = new AdminPackageCard();
        entity.setPackageName(dto.getPackageName());
        entity.setPackagePrice(dto.getPackagePrice());
        entity.setDiscountRate(dto.getDiscountRate());
        entity.setDescription(dto.getDescription());
        entity.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
        entity.setStatus(dto.getStatus() != null ? dto.getStatus() : AdminPackageCard.STATUS_ENABLED);
        entity.setAgentLevel(dto.getAgentLevel() != null ? dto.getAgentLevel() : 1);
        entity.setActivityPrice(dto.getActivityPrice());
        entity.setDurationType(dto.getDurationType());
        entity.setDurationValue(dto.getDurationValue());
        entity.setActivityStartTime(dto.getActivityStartTime());
        entity.setActivityEndTime(dto.getActivityEndTime());
        entity.setPackageImage(dto.getPackageImage());
        entity.setRebateRatio(dto.getRebateRatio());
        entity.setEstimatedRebate(dto.getEstimatedRebate());
        entity.setDeleted(0);
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateTime(LocalDateTime.now());

        // 校验有效数据中 sortOrder 不可重复
        LambdaQueryWrapper<AdminPackageCard> sortCheckWrapper = new LambdaQueryWrapper<>();
        sortCheckWrapper.eq(AdminPackageCard::getSortOrder, entity.getSortOrder())
                        .eq(AdminPackageCard::getStatus, AdminPackageCard.STATUS_ENABLED);
        if (adminPackageCardMapper.selectCount(sortCheckWrapper) > 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "排序值 " + entity.getSortOrder() + " 已被其他有效套餐使用，请设置不同的排序");
        }

        // 计算卡密总数
        int totalCardCount = 0;
        if (!CollectionUtils.isEmpty(dto.getCardConfigs())) {
            totalCardCount = dto.getCardConfigs().stream()
                    .mapToInt(CardConfigDTO::getCardCount)
                    .sum();
        }
        entity.setCardCount(totalCardCount);

        adminPackageCardMapper.insert(entity);
        log.info("代理商套餐创建成功, id: {}", entity.getId());

        // 同步返佣配置到 commission_config 表（config_type=2）
        syncAgentCommissionConfig(entity);

        // 保存卡密配置
        if (!CollectionUtils.isEmpty(dto.getCardConfigs())) {
            saveCardConfigs(entity.getId(), dto.getCardConfigs());
        }

        return convertToVO(entity);
    }

    /**
     * 更新代理商套餐
     *
     * @param id 套餐ID
     * @param dto 更新参数
     * @return 更新后的套餐
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public AgentPackageVO updateAgentPackage(Long id, AgentPackageUpdateDTO dto) {
        log.info("更新代理商套餐, id: {}", id);

        AdminPackageCard entity = adminPackageCardMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "代理商套餐不存在");
        }

        // 检查套餐名称是否重复（排除自身）
        if (StringUtils.hasText(dto.getPackageName()) && !dto.getPackageName().equals(entity.getPackageName())) {
            LambdaQueryWrapper<AdminPackageCard> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(AdminPackageCard::getPackageName, dto.getPackageName())
                   .ne(AdminPackageCard::getId, id);
            if (adminPackageCardMapper.selectCount(wrapper) > 0) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "套餐名称已存在");
            }
        }

        // 更新字段
        if (StringUtils.hasText(dto.getPackageName())) {
            entity.setPackageName(dto.getPackageName());
        }
        if (dto.getPackagePrice() != null) {
            entity.setPackagePrice(dto.getPackagePrice());
        }
        if (dto.getDiscountRate() != null) {
            entity.setDiscountRate(dto.getDiscountRate());
        }
        if (dto.getDescription() != null) {
            entity.setDescription(dto.getDescription());
        }
        if (dto.getSortOrder() != null) {
            entity.setSortOrder(dto.getSortOrder());
        }
        if (dto.getStatus() != null) {
            entity.setStatus(dto.getStatus());
        }
        if (dto.getAgentLevel() != null) {
            entity.setAgentLevel(dto.getAgentLevel());
        }

        // 校验有效数据中 sortOrder 不可重复（排除自身）
        LambdaQueryWrapper<AdminPackageCard> sortCheckWrapper = new LambdaQueryWrapper<>();
        sortCheckWrapper.eq(AdminPackageCard::getSortOrder, entity.getSortOrder())
                        .eq(AdminPackageCard::getStatus, AdminPackageCard.STATUS_ENABLED)
                        .ne(AdminPackageCard::getId, id);
        if (adminPackageCardMapper.selectCount(sortCheckWrapper) > 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "排序值 " + entity.getSortOrder() + " 已被其他有效套餐使用，请设置不同的排序");
        }

        if (dto.getActivityPrice() != null) {
            entity.setActivityPrice(dto.getActivityPrice());
        }
        if (dto.getDurationType() != null) {
            entity.setDurationType(dto.getDurationType());
        }
        if (dto.getDurationValue() != null) {
            entity.setDurationValue(dto.getDurationValue());
        }
        if (dto.getActivityStartTime() != null) {
            entity.setActivityStartTime(dto.getActivityStartTime());
        }
        if (dto.getActivityEndTime() != null) {
            entity.setActivityEndTime(dto.getActivityEndTime());
        }
        if (dto.getPackageImage() != null) {
            entity.setPackageImage(dto.getPackageImage());
        }
        if (dto.getRebateRatio() != null) {
            entity.setRebateRatio(dto.getRebateRatio());
        }
        if (dto.getEstimatedRebate() != null) {
            entity.setEstimatedRebate(dto.getEstimatedRebate());
        }

        // 更新卡密配置
        if (dto.getCardConfigs() != null) {
            // 删除旧配置
            agentPackageCardConfigMapper.deleteByAgentPackageId(id);
            
            // 保存新配置
            if (!dto.getCardConfigs().isEmpty()) {
                saveCardConfigs(id, dto.getCardConfigs());
            }
            
            // 更新卡密总数
            int totalCardCount = dto.getCardConfigs().stream()
                    .mapToInt(CardConfigDTO::getCardCount)
                    .sum();
            entity.setCardCount(totalCardCount);
        }

        entity.setUpdateTime(LocalDateTime.now());
        adminPackageCardMapper.updateById(entity);
        log.info("代理商套餐更新成功, id: {}", id);

        // 同步返佣配置到 commission_config 表（config_type=2）
        syncAgentCommissionConfig(entity);

        return convertToVO(entity);
    }


    /**
     * 删除代理商套餐（逻辑删除）
     *
     * @param id 套餐ID
     * @return 是否删除成功
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteAgentPackage(Long id) {
        log.info("删除代理商套餐, id: {}", id);

        AdminPackageCard entity = adminPackageCardMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "代理商套餐不存在");
        }

        // 逻辑删除套餐
        int rows = adminPackageCardMapper.deleteById(id);
        
        // 删除关联的卡密配置
        agentPackageCardConfigMapper.deleteByAgentPackageId(id);
        
        log.info("代理商套餐删除成功, id: {}", id);
        return rows > 0;
    }

    /**
     * 切换代理商套餐状态
     *
     * @param id 套餐ID
     * @param status 新状态
     * @return 是否切换成功
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean toggleAgentPackageStatus(Long id, Integer status) {
        log.info("切换代理商套餐状态, id: {}, status: {}", id, status);

        AdminPackageCard entity = adminPackageCardMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "代理商套餐不存在");
        }

        entity.setStatus(status);
        entity.setUpdateTime(LocalDateTime.now());
        int rows = adminPackageCardMapper.updateById(entity);
        
        log.info("代理商套餐状态切换成功, id: {}, status: {}", id, status);
        return rows > 0;
    }

    /**
     * 检查代理商功能是否启用
     *
     * @return 是否启用
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public boolean isAgentEnabled() {
        String value = systemConfigService.getConfigValueByKey(CONFIG_KEY_AGENT_ENABLED);
        return "true".equalsIgnoreCase(value);
    }

    /**
     * 切换代理商功能开关
     *
     * @param enabled 是否启用
     * @return 是否切换成功
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean toggleAgentEnabled(boolean enabled) {
        log.info("切换代理商功能开关, enabled: {}", enabled);

        LambdaQueryWrapper<com.example.ht.newdata.entity.SystemConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(com.example.ht.newdata.entity.SystemConfig::getConfigKey, CONFIG_KEY_AGENT_ENABLED);
        
        com.example.ht.newdata.entity.SystemConfig config = systemConfigService.getOne(wrapper);
        if (config == null) {
            // 如果配置不存在，创建新配置
            config = new com.example.ht.newdata.entity.SystemConfig();
            config.setGroupData(7);
            config.setName("代理商功能开关");
            config.setConfigKey(CONFIG_KEY_AGENT_ENABLED);
            config.setConfigValue(String.valueOf(enabled));
            config.setConfigDesc("是否启用代理商功能：true-启用，false-禁用");
            return systemConfigService.save(config);
        } else {
            config.setConfigValue(String.valueOf(enabled));
            return systemConfigService.updateById(config);
        }
    }


    /**
     * 保存卡密配置
     *
     * @param agentPackageId 代理商套餐ID
     * @param cardConfigs 卡密配置列表
     * @author BlackJack
     * @date 2026-01-12
     */
    private void saveCardConfigs(Long agentPackageId, List<CardConfigDTO> cardConfigs) {
        for (CardConfigDTO configDTO : cardConfigs) {
            Integer cardType = configDTO.getCardType() != null ? configDTO.getCardType() : 1;

            if (cardType == 1) {
                // 会员卡密配置 — 验证会员套餐
                AdminPackage membershipPackage = adminPackageMapper.selectById(configDTO.getMembershipPackageId());
                if (membershipPackage == null) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST,
                            "会员套餐不存在, ID: " + configDTO.getMembershipPackageId());
                }
                if (membershipPackage.getStatus() != null && membershipPackage.getStatus() != 1) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST,
                            "会员套餐「" + membershipPackage.getPackageName() + "」已禁用，请选择启用状态的套餐");
                }
            } else if (cardType == 2) {
                // 代理商卡密配置 — 验证目标代理商套餐
                if (configDTO.getTargetAgentPackageId() == null) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST, "代理商卡密配置必须指定目标代理商套餐ID");
                }
                AdminPackageCard targetPkg = adminPackageCardMapper.selectById(configDTO.getTargetAgentPackageId());
                if (targetPkg == null) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST,
                            "目标代理商套餐不存在, ID: " + configDTO.getTargetAgentPackageId());
                }
            }

            AgentPackageCardConfig config = new AgentPackageCardConfig();
            config.setAgentPackageId(agentPackageId);
            config.setMembershipPackageId(configDTO.getMembershipPackageId());
            config.setCardCount(configDTO.getCardCount());
            config.setCardType(cardType);
            config.setTargetAgentPackageId(configDTO.getTargetAgentPackageId());
            config.setCreateTime(LocalDateTime.now());
            config.setUpdateTime(LocalDateTime.now());

            agentPackageCardConfigMapper.insert(config);
        }
        log.info("卡密配置保存成功, agentPackageId: {}, configCount: {}", agentPackageId, cardConfigs.size());
    }

    /**
     * 将实体转换为VO
     *
     * @param entity 实体
     * @return VO
     * @author BlackJack
     * @date 2026-01-12
     */
    private AgentPackageVO convertToVO(AdminPackageCard entity) {
        AgentPackageVO vo = new AgentPackageVO();
        BeanUtils.copyProperties(entity, vo);

        // 查询卡密配置
        List<AgentPackageCardConfig> configs = agentPackageCardConfigMapper.selectByAgentPackageId(entity.getId());
        if (!CollectionUtils.isEmpty(configs)) {
            // 获取所有会员套餐ID（cardType=1）
            List<Long> membershipPackageIds = configs.stream()
                    .filter(c -> c.getCardType() == null || c.getCardType() == 1)
                    .map(AgentPackageCardConfig::getMembershipPackageId)
                    .filter(id -> id != null)
                    .collect(Collectors.toList());

            // 获取所有目标代理商套餐ID（cardType=2）
            List<Long> targetAgentPackageIds = configs.stream()
                    .filter(c -> c.getCardType() != null && c.getCardType() == 2)
                    .map(AgentPackageCardConfig::getTargetAgentPackageId)
                    .filter(id -> id != null)
                    .collect(Collectors.toList());

            // 批量查询会员套餐名称
            Map<Long, String> packageNameMap = new java.util.HashMap<>();
            if (!membershipPackageIds.isEmpty()) {
                List<AdminPackage> membershipPackages = adminPackageMapper.selectBatchIds(membershipPackageIds);
                packageNameMap = membershipPackages.stream()
                        .collect(Collectors.toMap(
                                p -> p.getId().longValue(),
                                AdminPackage::getPackageName,
                                (v1, v2) -> v1
                        ));
            }

            // 批量查询目标代理商套餐名称
            Map<Long, String> agentPackageNameMap = new java.util.HashMap<>();
            if (!targetAgentPackageIds.isEmpty()) {
                List<AdminPackageCard> agentPackages = adminPackageCardMapper.selectBatchIds(targetAgentPackageIds);
                agentPackageNameMap = agentPackages.stream()
                        .collect(Collectors.toMap(
                                AdminPackageCard::getId,
                                AdminPackageCard::getPackageName,
                                (v1, v2) -> v1
                        ));
            }

            // 组装卡密配置VO
            Map<Long, String> finalPackageNameMap = packageNameMap;
            Map<Long, String> finalAgentPackageNameMap = agentPackageNameMap;
            List<AgentCardConfigVO> cardConfigVOs = configs.stream().map(config -> {
                AgentCardConfigVO configVO = new AgentCardConfigVO();
                configVO.setId(config.getId());
                configVO.setMembershipPackageId(config.getMembershipPackageId());
                configVO.setCardCount(config.getCardCount());
                int cardType = config.getCardType() != null ? config.getCardType() : 1;
                configVO.setCardType(cardType);

                if (cardType == 2) {
                    configVO.setTargetAgentPackageId(config.getTargetAgentPackageId());
                    configVO.setTargetAgentPackageName(
                            finalAgentPackageNameMap.getOrDefault(config.getTargetAgentPackageId(), ""));
                } else {
                    configVO.setMembershipPackageName(
                            finalPackageNameMap.getOrDefault(config.getMembershipPackageId(), ""));
                }
                return configVO;
            }).collect(Collectors.toList());

            vo.setCardConfigs(cardConfigVOs);
        } else {
            vo.setCardConfigs(new ArrayList<>());
        }

        return vo;
    }

    // ==================== 代理商卡密生成 ====================

    /**
     * 生成代理商卡密
     *
     * @param agentPackageId 代理商套餐ID
     * @param quantity 生成数量
     * @return 实际生成数量
     * @author BlackJack
     * @date 2026-02-15
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int generateAgentCards(Long agentPackageId, Integer quantity) {
        log.info("生成代理商卡密，套餐ID: {}, 数量: {}", agentPackageId, quantity);

        // 1. 校验套餐存在
        AdminPackageCard packageCard = adminPackageCardMapper.selectById(agentPackageId);
        if (packageCard == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "代理商套餐不存在");
        }

        // 2. 批量生成卡密
        String batchNo = "AGENT_BATCH_" + System.currentTimeMillis() + "_" + cn.hutool.core.util.RandomUtil.randomNumbers(4);
        Set<String> existingAccounts = new HashSet<>();
        List<AdminCardSecret> cards = new ArrayList<>();

        for (int i = 0; i < quantity; i++) {
            AdminCardSecret card = new AdminCardSecret();
            card.setCardType(AdminCardSecret.CARD_TYPE_AGENT);
            card.setAgentPackageId(agentPackageId);
            card.setBatchNo(batchNo);
            card.setCardAccount(generateAgentCardAccount(existingAccounts));
            card.setIsActivated(AdminCardSecret.ACTIVATED_NO);
            card.setDeleted(0);
            card.setCreateTime(LocalDateTime.now());
            card.setUpdateTime(LocalDateTime.now());
            cards.add(card);
        }

        for (AdminCardSecret card : cards) {
            adminCardSecretMapper.insert(card);
        }

        log.info("生成代理商卡密完成，套餐ID: {}, 数量: {}, 批次号: {}", agentPackageId, cards.size(), batchNo);
        return cards.size();
    }

    /**
     * 生成代理商卡密卡号（前缀 AGENT）
     */
    private String generateAgentCardAccount(Set<String> existingAccounts) {
        String cardAccount;
        do {
            cardAccount = "wwy" + String.valueOf(System.currentTimeMillis()).substring(5)
                    + cn.hutool.core.util.RandomUtil.randomNumbers(6);
        } while (existingAccounts.contains(cardAccount));
        existingAccounts.add(cardAccount);
        return cardAccount;
    }

    /**
     * 同步返佣配置到 commission_config 表（代理商套餐）
     * 参照 AdminPackageServiceImpl.syncCommissionConfig() 的会员套餐同步逻辑
     */
    private void syncAgentCommissionConfig(AdminPackageCard packageCard) {
        if (packageCard == null || packageCard.getId() == null) {
            return;
        }

        Long packageId = packageCard.getId();
        BigDecimal rebateRatio = packageCard.getRebateRatio();

        // 查询是否已存在配置（config_type=2）
        CommissionConfig existingConfig = commissionConfigMapper.selectByPackageIdAndType(
                packageId, CommissionConfig.CONFIG_TYPE_AGENT);

        LocalDateTime now = LocalDateTime.now();

        if (existingConfig != null) {
            // 更新现有配置
            existingConfig.setCommissionRate(rebateRatio != null ? rebateRatio : BigDecimal.ZERO);
            existingConfig.setStatus(packageCard.getStatus() != null ? packageCard.getStatus() : 1);
            existingConfig.setUpdateTime(now);
            commissionConfigMapper.updateById(existingConfig);
            log.info("同步更新代理商 commission_config，packageId：{}，返佣比例：{}", packageId, rebateRatio);
        } else {
            // 新增配置
            CommissionConfig newConfig = new CommissionConfig();
            newConfig.setPackageId(packageId);
            newConfig.setCommissionRate(rebateRatio != null ? rebateRatio : BigDecimal.ZERO);
            newConfig.setConfigType(CommissionConfig.CONFIG_TYPE_AGENT);
            newConfig.setStatus(packageCard.getStatus() != null ? packageCard.getStatus() : 1);
            newConfig.setCreateTime(now);
            newConfig.setUpdateTime(now);
            commissionConfigMapper.insert(newConfig);
            log.info("同步新增代理商 commission_config，packageId：{}，返佣比例：{}", packageId, rebateRatio);
        }
    }
}
