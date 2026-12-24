package com.example.ht.membership.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.common.PageResult;
import com.example.ht.membership.dto.CardSecretExportDTO;
import com.example.ht.membership.dto.CardSecretQueryDTO;
import com.example.ht.membership.dto.CardSecretVO;
import com.example.ht.membership.service.CardSecretService;
import com.example.ht.newdata.entity.AdminCardSecret;
import com.example.ht.newdata.entity.AdminPackage;
import com.example.ht.newdata.entity.AdminPackageCard;
import com.example.ht.newdata.mapper.AdminCardSecretMapper;
import com.example.ht.newdata.mapper.AdminPackageMapper;
import com.example.ht.newdata.mapper.AdminPackageCardMapper;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 卡密查询服务实现类
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CardSecretServiceImpl implements CardSecretService {

    private final AdminCardSecretMapper cardSecretMapper;
    private final AdminPackageMapper packageMapper;
    private final AdminPackageCardMapper adminPackageCardMapper;
    private final UserMapper userMapper;

    @Override
    public PageResult<CardSecretVO> queryCardSecrets(CardSecretQueryDTO queryDTO) {
        log.info("查询卡密列表，条件：{}", queryDTO);
        
        // 构建查询条件
        LambdaQueryWrapper<AdminCardSecret> queryWrapper = buildQueryWrapper(queryDTO);
        queryWrapper.orderByDesc(AdminCardSecret::getCreateTime);
        
        // 分页查询
        IPage<AdminCardSecret> pageResult = cardSecretMapper.selectPage(
            new Page<>(queryDTO.getPage(), queryDTO.getPageSize()),
            queryWrapper
        );
        
        // 转换为VO
        List<CardSecretVO> voList = convertToVOList(pageResult.getRecords());
        
        return new PageResult<>(voList, pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @Override
    public CardSecretVO getCardSecretDetail(Long id) {
        log.info("获取卡密详情，id：{}", id);
        
        AdminCardSecret cardSecret = cardSecretMapper.selectById(id);
        if (cardSecret == null || cardSecret.getDeleted() == 1) {
            log.warn("卡密不存在或已删除，id：{}", id);
            return null;
        }
        
        return convertToVO(cardSecret, true);
    }

    @Override
    public List<CardSecretExportDTO> getExportData(CardSecretQueryDTO queryDTO) {
        log.info("获取导出数据，条件：{}", queryDTO);
        
        // 构建查询条件
        LambdaQueryWrapper<AdminCardSecret> queryWrapper = buildQueryWrapper(queryDTO);
        queryWrapper.orderByDesc(AdminCardSecret::getCreateTime);
        
        // 查询所有符合条件的数据
        List<AdminCardSecret> cardSecrets = cardSecretMapper.selectList(queryWrapper);
        
        // 转换为导出DTO
        return convertToExportDTOList(cardSecrets);
    }

    @Override
    public long countByCondition(CardSecretQueryDTO queryDTO) {
        LambdaQueryWrapper<AdminCardSecret> queryWrapper = buildQueryWrapper(queryDTO);
        return cardSecretMapper.selectCount(queryWrapper);
    }

    /**
     * 构建查询条件
     *
     * @param queryDTO 查询条件
     * @return 查询包装器
     * @author BlackJack
     * @date 2026-01-12
     */
    private LambdaQueryWrapper<AdminCardSecret> buildQueryWrapper(CardSecretQueryDTO queryDTO) {
        LambdaQueryWrapper<AdminCardSecret> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AdminCardSecret::getDeleted, 0);
        
        // 按套餐筛选
        if (queryDTO.getPackageId() != null) {
            queryWrapper.eq(AdminCardSecret::getPackageId, queryDTO.getPackageId());
        }
        
        // ★ 修正22：按持有人筛选，改用 current_owner_id
        if (queryDTO.getAgentId() != null) {
            queryWrapper.eq(AdminCardSecret::getCurrentOwnerId, queryDTO.getAgentId());
        }
        
        // 按激活状态筛选
        if (queryDTO.getIsActivated() != null) {
            queryWrapper.eq(AdminCardSecret::getIsActivated, queryDTO.getIsActivated());
        }
        
        // 按创建时间筛选
        if (queryDTO.getStartTime() != null) {
            queryWrapper.ge(AdminCardSecret::getCreateTime, queryDTO.getStartTime());
        }
        if (queryDTO.getEndTime() != null) {
            queryWrapper.le(AdminCardSecret::getCreateTime, queryDTO.getEndTime());
        }
        
        // 按卡号模糊搜索
        if (StringUtils.hasText(queryDTO.getCardAccount())) {
            queryWrapper.like(AdminCardSecret::getCardAccount, queryDTO.getCardAccount());
        }

        // 按卡密类型筛选
        if (queryDTO.getCardType() != null) {
            queryWrapper.eq(AdminCardSecret::getCardType, queryDTO.getCardType());
        }
        
        return queryWrapper;
    }

    /**
     * 批量转换为VO列表
     *
     * @param cardSecrets 卡密列表
     * @return VO列表
     * @author BlackJack
     * @date 2026-01-12
     */
    private List<CardSecretVO> convertToVOList(List<AdminCardSecret> cardSecrets) {
        if (cardSecrets == null || cardSecrets.isEmpty()) {
            return new ArrayList<>();
        }

        // 收集需要查询的ID
        Set<Long> packageIds = cardSecrets.stream()
            .map(AdminCardSecret::getPackageId)
            .filter(id -> id != null && id > 0)
            .collect(Collectors.toSet());

        Set<Long> agentIds = cardSecrets.stream()
            .map(AdminCardSecret::getAgentId)
            .filter(id -> id != null && id > 0)
            .collect(Collectors.toSet());

        Set<Long> userIds = cardSecrets.stream()
            .map(AdminCardSecret::getUserId)
            .filter(id -> id != null && id > 0)
            .collect(Collectors.toSet());

        Set<Long> agentPackageIds = cardSecrets.stream()
            .map(AdminCardSecret::getAgentPackageId)
            .filter(id -> id != null && id > 0)
            .collect(Collectors.toSet());

        // 批量查询关联数据
        Map<Long, String> packageNameMap = getPackageNameMap(packageIds);
        Map<Long, String> userNameMap = getUserNameMap(agentIds, userIds);
        Map<Long, String> agentPackageNameMap = getAgentPackageNameMap(agentPackageIds);

        // 转换
        return cardSecrets.stream()
            .map(card -> convertToVO(card, packageNameMap, userNameMap, agentPackageNameMap, false))
            .collect(Collectors.toList());
    }

    /**
     * 转换单个卡密为VO
     *
     * @param cardSecret 卡密实体
     * @param showFullCard 是否显示完整卡号
     * @return VO
     * @author BlackJack
     * @date 2026-01-12
     */
    private CardSecretVO convertToVO(AdminCardSecret cardSecret, boolean showFullCard) {
        Set<Long> packageIds = cardSecret.getPackageId() != null && cardSecret.getPackageId() > 0
            ? java.util.Collections.singleton(cardSecret.getPackageId()) : java.util.Collections.emptySet();
        Set<Long> userIds = new java.util.HashSet<>();
        if (cardSecret.getAgentId() != null && cardSecret.getAgentId() > 0) {
            userIds.add(cardSecret.getAgentId());
        }
        if (cardSecret.getUserId() != null && cardSecret.getUserId() > 0) {
            userIds.add(cardSecret.getUserId());
        }

        Set<Long> agentPackageIds = cardSecret.getAgentPackageId() != null && cardSecret.getAgentPackageId() > 0
            ? java.util.Collections.singleton(cardSecret.getAgentPackageId()) : java.util.Collections.emptySet();

        Map<Long, String> packageNameMap = getPackageNameMap(packageIds);
        Map<Long, String> userNameMap = getUserNameMap(userIds, java.util.Collections.emptySet());
        Map<Long, String> agentPackageNameMap = getAgentPackageNameMap(agentPackageIds);

        return convertToVO(cardSecret, packageNameMap, userNameMap, agentPackageNameMap, showFullCard);
    }

    /**
     * 转换单个卡密为VO（带缓存数据）
     *
     * @param cardSecret 卡密实体
     * @param packageNameMap 套餐名称映射
     * @param userNameMap 用户名称映射
     * @param agentPackageNameMap 代理商套餐名称映射
     * @param showFullCard 是否显示完整卡号
     * @return VO
     * @author BlackJack
     * @date 2026-01-12
     * @update BlackJack 2026-02-15 增加 cardType、agentPackageId、agentPackageName 字段
     */
    private CardSecretVO convertToVO(AdminCardSecret cardSecret,
                                      Map<Long, String> packageNameMap,
                                      Map<Long, String> userNameMap,
                                      Map<Long, String> agentPackageNameMap,
                                      boolean showFullCard) {
        CardSecretVO vo = new CardSecretVO();
        vo.setId(cardSecret.getId().longValue());
        vo.setCardAccount(cardSecret.getCardAccount());
        vo.setMaskedCardAccount(maskCardAccount(cardSecret.getCardAccount()));
        vo.setCardPassword(showFullCard ? cardSecret.getCardPassword() : null);
        vo.setPackageId(cardSecret.getPackageId());
        vo.setPackageName(packageNameMap.getOrDefault(cardSecret.getPackageId(), ""));
        vo.setAgentId(cardSecret.getAgentId());
        vo.setAgentName(userNameMap.getOrDefault(cardSecret.getAgentId(), ""));
        vo.setBatchNo(cardSecret.getBatchNo());
        vo.setIsActivated(cardSecret.getIsActivated());
        vo.setActivatedText(cardSecret.getIsActivated() == 1 ? "已激活" : "未激活");
        vo.setUserId(cardSecret.getUserId());
        vo.setUserName(userNameMap.getOrDefault(cardSecret.getUserId(), ""));
        vo.setUsedTime(cardSecret.getUsedTime());
        vo.setExpireTime(cardSecret.getExpireTime());
        vo.setCreateTime(cardSecret.getCreateTime());
        vo.setCardType(cardSecret.getCardType() != null ? cardSecret.getCardType() : 1);
        vo.setCardTypeText(cardSecret.getCardType() != null && cardSecret.getCardType() == 2 ? "代理商卡密" : "会员卡密");
        vo.setAgentPackageId(cardSecret.getAgentPackageId());
        vo.setAgentPackageName(agentPackageNameMap.getOrDefault(cardSecret.getAgentPackageId(), ""));

        return vo;
    }

    /**
     * 批量转换为导出DTO列表
     *
     * @param cardSecrets 卡密列表
     * @return 导出DTO列表
     * @author BlackJack
     * @date 2026-01-12
     */
    private List<CardSecretExportDTO> convertToExportDTOList(List<AdminCardSecret> cardSecrets) {
        if (cardSecrets == null || cardSecrets.isEmpty()) {
            return new ArrayList<>();
        }
        
        // 收集需要查询的ID
        Set<Long> packageIds = cardSecrets.stream()
            .map(AdminCardSecret::getPackageId)
            .filter(id -> id != null && id > 0)
            .collect(Collectors.toSet());
        
        Set<Long> agentIds = cardSecrets.stream()
            .map(AdminCardSecret::getAgentId)
            .filter(id -> id != null && id > 0)
            .collect(Collectors.toSet());
        
        Set<Long> userIds = cardSecrets.stream()
            .map(AdminCardSecret::getUserId)
            .filter(id -> id != null && id > 0)
            .collect(Collectors.toSet());
        
        // 批量查询关联数据
        Map<Long, String> packageNameMap = getPackageNameMap(packageIds);
        Map<Long, String> userNameMap = getUserNameMap(agentIds, userIds);
        
        // 转换
        return cardSecrets.stream()
            .map(card -> {
                CardSecretExportDTO dto = new CardSecretExportDTO();
                dto.setCardAccount(card.getCardAccount());
                dto.setCardPassword(card.getCardPassword());
                dto.setPackageName(packageNameMap.getOrDefault(card.getPackageId(), ""));
                dto.setAgentName(userNameMap.getOrDefault(card.getAgentId(), ""));
                dto.setActivatedText(card.getIsActivated() == 1 ? "已激活" : "未激活");
                dto.setUserName(userNameMap.getOrDefault(card.getUserId(), ""));
                dto.setUsedTime(card.getUsedTime());
                dto.setCreateTime(card.getCreateTime());
                return dto;
            })
            .collect(Collectors.toList());
    }

    /**
     * 获取套餐名称映射
     *
     * @param packageIds 套餐ID集合
     * @return 套餐ID到名称的映射
     * @author BlackJack
     * @date 2026-01-12
     */
    private Map<Long, String> getPackageNameMap(Set<Long> packageIds) {
        if (packageIds == null || packageIds.isEmpty()) {
            return java.util.Collections.emptyMap();
        }

        List<AdminPackage> packages = packageMapper.selectBatchIds(
            packageIds.stream().map(Long::intValue).collect(Collectors.toList())
        );

        return packages.stream()
            .collect(Collectors.toMap(
                p -> p.getId().longValue(),
                AdminPackage::getPackageName,
                (v1, v2) -> v1
            ));
    }

    /**
     * 获取代理商套餐名称映射
     *
     * @param agentPackageIds 代理商套餐ID集合
     * @return 代理商套餐ID到名称的映射
     * @author BlackJack
     * @date 2026-02-15
     */
    private Map<Long, String> getAgentPackageNameMap(Set<Long> agentPackageIds) {
        if (agentPackageIds == null || agentPackageIds.isEmpty()) {
            return java.util.Collections.emptyMap();
        }
        List<AdminPackageCard> packages = adminPackageCardMapper.selectBatchIds(new ArrayList<>(agentPackageIds));
        return packages.stream()
            .collect(Collectors.toMap(
                AdminPackageCard::getId,
                AdminPackageCard::getPackageName,
                (v1, v2) -> v1
            ));
    }

    /**
     * 获取用户名称映射
     *
     * @param agentIds 代理商ID集合
     * @param userIds 用户ID集合
     * @return 用户ID到名称的映射
     * @author BlackJack
     * @date 2026-01-12
     */
    private Map<Long, String> getUserNameMap(Set<Long> agentIds, Set<Long> userIds) {
        Set<Long> allUserIds = new java.util.HashSet<>();
        if (agentIds != null) {
            allUserIds.addAll(agentIds);
        }
        if (userIds != null) {
            allUserIds.addAll(userIds);
        }
        
        if (allUserIds.isEmpty()) {
            return java.util.Collections.emptyMap();
        }
        
        List<User> users = userMapper.selectBatchIds(new ArrayList<>(allUserIds));
        
        return users.stream()
            .collect(Collectors.toMap(
                User::getId,
                u -> u.getNickname() != null ? u.getNickname() : (u.getUsername() != null ? u.getUsername() : ""),
                (v1, v2) -> v1
            ));
    }

    /**
     * 隐藏卡号中间部分
     *
     * @param cardAccount 完整卡号
     * @return 隐藏后的卡号
     * @author BlackJack
     * @date 2026-01-12
     */
    private String maskCardAccount(String cardAccount) {
        if (cardAccount == null || cardAccount.length() <= 6) {
            return cardAccount;
        }
        
        int length = cardAccount.length();
        int showStart = 3;
        int showEnd = 3;
        int maskLength = length - showStart - showEnd;
        
        if (maskLength <= 0) {
            return cardAccount;
        }
        
        StringBuilder masked = new StringBuilder();
        masked.append(cardAccount.substring(0, showStart));
        for (int i = 0; i < maskLength; i++) {
            masked.append("*");
        }
        masked.append(cardAccount.substring(length - showEnd));
        
        return masked.toString();
    }
}
