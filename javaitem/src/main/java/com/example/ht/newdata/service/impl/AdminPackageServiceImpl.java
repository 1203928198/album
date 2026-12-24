package com.example.ht.newdata.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.newdata.entity.AdminPackage;
import com.example.ht.newdata.mapper.AdminPackageMapper;
import com.example.ht.newdata.service.AdminPackageService;
import com.example.ht.common.PageResult;
import com.example.ht.common.MpProductIdSupport;
import com.example.ht.membership.dto.PackageBenefitDTO;
import com.example.ht.membership.entity.CommissionConfig;
import com.example.ht.membership.entity.MembershipBenefitDefine;
import com.example.ht.membership.entity.MembershipPackageBenefit;
import com.example.ht.membership.mapper.CommissionConfigMapper;
import com.example.ht.membership.mapper.MembershipBenefitDefineMapper;
import com.example.ht.membership.mapper.MembershipPackageBenefitMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 套餐信息表Service实现类
 *
 * @author ht
 * @update BlackJack 2026-01-12 增加权益关联保存和查询方法实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminPackageServiceImpl extends ServiceImpl<AdminPackageMapper, AdminPackage> implements AdminPackageService {

    private final MembershipPackageBenefitMapper packageBenefitMapper;
    private final MembershipBenefitDefineMapper benefitDefineMapper;
    private final CommissionConfigMapper commissionConfigMapper;

    @Override
    public PageResult<AdminPackage> getPackageList(Integer page, Integer pageSize, Integer status) {
        log.info("查询套餐列表，页码：{}，每页数量：{}，状态：{}", page, pageSize, status);
        
        LambdaQueryWrapper<AdminPackage> queryWrapper = new LambdaQueryWrapper<>();
        if (status != null) {
            queryWrapper.eq(AdminPackage::getStatus, status);
        }
        queryWrapper.orderByAsc(AdminPackage::getLevel)
                    .orderByAsc(AdminPackage::getId);
        
        IPage<AdminPackage> pageResult = this.page(new Page<>(page, pageSize), queryWrapper);
        
        return new PageResult<>(pageResult.getRecords(), pageResult.getTotal(), pageResult.getSize(), pageResult.getCurrent());
    }

    @Override
    public List<AdminPackage> getByStatus(Integer status) {
        log.info("根据状态查询套餐列表，状态：{}", status);
        return baseMapper.findByStatus(status);
    }

    @Override
    public AdminPackage getByPackageName(String packageName) {
        log.info("根据套餐名称查询套餐，套餐名称：{}", packageName);
        if (!StringUtils.hasText(packageName)) {
            return null;
        }
        return baseMapper.findByPackageName(packageName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean addPackage(AdminPackage adminPackage) {
        log.info("添加套餐，套餐名称：{}", adminPackage.getPackageName());
        // 验证套餐名称是否已存在
        AdminPackage existing = baseMapper.findByPackageName(adminPackage.getPackageName());
        if (existing != null) {
            log.warn("套餐名称已存在，套餐名称：{}", adminPackage.getPackageName());
            return false;
        }
        
        // 如果未指定level，自动计算 level = 当前最大level + 1
        if (adminPackage.getLevel() == null) {
            Integer maxLevel = baseMapper.selectMaxLevel();
            adminPackage.setLevel(maxLevel == null ? 1 : maxLevel + 1);
            log.info("自动分配套餐等级：{}", adminPackage.getLevel());
        }
        
        return this.save(adminPackage);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updatePackage(AdminPackage adminPackage) {
        log.info("更新套餐，ID：{}", adminPackage.getId());
        return this.updateById(adminPackage);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deletePackage(Integer id) {
        log.info("删除套餐，ID：{}", id);
        return this.removeById(id);
    }

    /**
     * 保存套餐及其权益关联
     *
     * @param adminPackage 套餐信息
     * @param benefits 权益关联列表
     * @return 保存后的套餐（包含ID）
     * @author BlackJack
     * @date 2026-01-12
     * @update BlackJack 2026-01-15 新增套餐时自动计算level = 当前最大level + 1
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminPackage savePackageWithBenefits(AdminPackage adminPackage, List<PackageBenefitDTO> benefits) {
        log.info("保存套餐及权益关联，套餐名称：{},unit：{}", adminPackage.getPackageName(),adminPackage.getUnit());

        // 设置默认值
        if (adminPackage.getSortOrder() == null) {
            adminPackage.setSortOrder(0);
        }
        if (adminPackage.getStatus() == null) {
            adminPackage.setStatus(AdminPackage.STATUS_ENABLED);
        }
        if (adminPackage.getDeleted() == null) {
            adminPackage.setDeleted(0);
        }

        // 如果未指定level，自动计算 level = 当前最大level + 1
        if (adminPackage.getLevel() == null) {
            Integer maxLevel = baseMapper.selectMaxLevel();
            adminPackage.setLevel(maxLevel == null ? 1 : maxLevel + 1);
            log.info("自动分配套餐等级：{}", adminPackage.getLevel());
        } else {
            // 指定了 level，校验有效数据中 level 不可重复
            LambdaQueryWrapper<AdminPackage> levelWrapper = new LambdaQueryWrapper<>();
            levelWrapper.eq(AdminPackage::getLevel, adminPackage.getLevel())
                        .eq(AdminPackage::getStatus, AdminPackage.STATUS_ENABLED);
            long count = this.count(levelWrapper);
            if (count > 0) {
                throw new RuntimeException("等级值 " + adminPackage.getLevel() + " 已被其他有效套餐使用，请设置不同的等级");
            }
        }

        adminPackage.setCreateTime(LocalDateTime.now());
        adminPackage.setUpdateTime(LocalDateTime.now());
        
        // 保存套餐
        this.save(adminPackage);
        log.info("套餐保存成功，ID：{}，等级：{}", adminPackage.getId(), adminPackage.getLevel());

        // 同步返佣配置到 commission_config 表
        syncCommissionConfig(adminPackage);

        // 保存权益关联
        if (benefits != null && !benefits.isEmpty()) {
            saveBenefitAssociations(adminPackage.getId().longValue(), benefits);
        }
        
        return adminPackage;
    }

    /**
     * 更新套餐及其权益关联
     *
     * @param adminPackage 套餐信息
     * @param benefits 权益关联列表
     * @return 更新后的套餐
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminPackage updatePackageWithBenefits(AdminPackage adminPackage, List<PackageBenefitDTO> benefits) {
        log.info("更新套餐及权益关联，套餐ID：{}", adminPackage.getId());
        
        adminPackage.setUpdateTime(LocalDateTime.now());
        
        // 更新套餐
        this.updateById(adminPackage);
        log.info("套餐更新成功，ID：{}", adminPackage.getId());

        // 同步返佣配置到 commission_config 表
        syncCommissionConfig(adminPackage);

        // 删除原有权益关联
        LambdaQueryWrapper<MembershipPackageBenefit> deleteWrapper = new LambdaQueryWrapper<>();
        deleteWrapper.eq(MembershipPackageBenefit::getPackageId, adminPackage.getId().longValue());
        packageBenefitMapper.delete(deleteWrapper);
        
        // 保存新的权益关联
        if (benefits != null && !benefits.isEmpty()) {
            saveBenefitAssociations(adminPackage.getId().longValue(), benefits);
        }
        
        return adminPackage;
    }

    /**
     * 获取套餐详情（包含权益列表）
     *
     * @param id 套餐ID
     * @return 套餐详情（包含权益列表）
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public AdminPackage getPackageWithBenefits(Integer id) {
        log.info("获取套餐详情（包含权益），ID：{}", id);
        return this.getById(id);
    }

    /**
     * 获取套餐的权益列表
     *
     * @param packageId 套餐ID
     * @return 权益列表
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public List<PackageBenefitDTO> getPackageBenefits(Long packageId) {
        log.info("获取套餐权益列表，packageId：{}", packageId);
        
        // 查询套餐权益关联
        List<MembershipPackageBenefit> packageBenefits = packageBenefitMapper.selectByPackageId(packageId);
        if (packageBenefits.isEmpty()) {
            return new ArrayList<>();
        }
        
        // 获取所有权益ID
        List<Long> benefitIds = packageBenefits.stream()
                .map(MembershipPackageBenefit::getBenefitId)
                .collect(Collectors.toList());
        
        // 批量查询权益详情
        List<MembershipBenefitDefine> benefits = benefitDefineMapper.selectBatchIds(benefitIds);
        Map<Long, MembershipBenefitDefine> benefitMap = benefits.stream()
                .collect(Collectors.toMap(MembershipBenefitDefine::getId, b -> b));
        
        // 组装结果
        return packageBenefits.stream().map(pb -> {
            PackageBenefitDTO dto = new PackageBenefitDTO();
            dto.setBenefitId(pb.getBenefitId());
            dto.setIsEnabled(pb.getIsEnabled());
            dto.setBenefitValue(pb.getBenefitValue());
            
            MembershipBenefitDefine benefit = benefitMap.get(pb.getBenefitId());
            if (benefit != null) {
                dto.setBenefitName(benefit.getBenefitName());
                dto.setBenefitIcon(benefit.getBenefitIcon());
            }
            
            return dto;
        }).collect(Collectors.toList());
    }

    /**
     * 保存权益关联
     *
     * @param packageId 套餐ID
     * @param benefits 权益列表
     * @author BlackJack
     * @date 2026-01-12
     */
    private void saveBenefitAssociations(Long packageId, List<PackageBenefitDTO> benefits) {
        log.info("保存套餐权益关联，packageId：{}，权益数量：{}", packageId, benefits.size());
        
        LocalDateTime now = LocalDateTime.now();
        for (PackageBenefitDTO dto : benefits) {
            MembershipPackageBenefit entity = new MembershipPackageBenefit();
            entity.setPackageId(packageId);
            entity.setBenefitId(dto.getBenefitId());
            entity.setIsEnabled(dto.getIsEnabled() != null ? dto.getIsEnabled() : 1);
            entity.setBenefitValue(dto.getBenefitValue());
            entity.setCreateTime(now);
            entity.setUpdateTime(now);
            
            packageBenefitMapper.insert(entity);
        }
        
        log.info("套餐权益关联保存成功，packageId：{}", packageId);
    }

    /**
     * 更新套餐状态
     *
     * @param id 套餐ID
     * @param status 状态：0-禁用，1-启用
     * @return 是否成功
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateStatus(Integer id, Integer status) {
        log.info("更新套餐状态，ID：{}，状态：{}", id, status);
        
        AdminPackage adminPackage = this.getById(id);
        if (adminPackage == null) {
            log.warn("套餐不存在，ID：{}", id);
            return false;
        }
        
        adminPackage.setStatus(status);
        adminPackage.setUpdateTime(LocalDateTime.now());
        
        return this.updateById(adminPackage);
    }

    /**
     * 更新套餐等级
     *
     * @param id 套餐ID
     * @param level 等级值（必须为正整数）
     * @return 是否成功
     * @author BlackJack
     * @date 2026-01-15
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateLevel(Integer id, Integer level) {
        log.info("更新套餐等级，ID：{}，等级：{}", id, level);

        AdminPackage adminPackage = this.getById(id);
        if (adminPackage == null) {
            log.warn("套餐不存在，ID：{}", id);
            return false;
        }

        // 校验有效数据中 level 不可重复（排除自身，排除已删除）
        LambdaQueryWrapper<AdminPackage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AdminPackage::getLevel, level)
               .ne(AdminPackage::getId, id)
               .eq(AdminPackage::getStatus, AdminPackage.STATUS_ENABLED);
        long count = this.count(wrapper);
        if (count > 0) {
            log.warn("等级值重复，level：{}，已被其他有效套餐使用", level);
            throw new RuntimeException("等级值 " + level + " 已被其他有效套餐使用，请设置不同的等级");
        }

        adminPackage.setLevel(level);
        adminPackage.setUpdateTime(LocalDateTime.now());

        return this.updateById(adminPackage);
    }

    /**
     * 单独更新微信道具ID（mp_product_id）。
     *
     * <p>见接口注释：{@code updateById} 忽略 null 字段，所以清空必须走显式 set/setSql；
     * 空串又会在唯一索引 mp_product_id 上互相冲突，因此清空一律置 NULL。</p>
     *
     * @param id          套餐ID
     * @param mpProductId 微信道具ID；空白/null/空串 = 清空（置 NULL）
     * @return 是否更新成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateMpProductId(Integer id, String mpProductId) {
        if (id == null) {
            return false;
        }
        String value = trimToNull(mpProductId);
        LambdaUpdateWrapper<AdminPackage> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(AdminPackage::getId, id);
        if (value != null) {
            wrapper.set(AdminPackage::getMpProductId, value);
        } else {
            // 不用 set(..., null)：MP 的 set 在部分版本会跳过 null，这里直接写 SQL 保证清空生效
            wrapper.setSql("mp_product_id = NULL");
        }
        boolean ok = this.update(wrapper);
        log.info("更新微信道具ID，套餐ID：{}，道具ID：{}，结果：{}", id, value, ok);
        return ok;
    }

    /** 去掉首尾空白；空白/null 返回 null（用于"留空 = 未绑定 = NULL"语义） */
    private static String trimToNull(String value) {
        return MpProductIdSupport.trimToNull(value);
    }

    /**
     * 同步返佣配置到 commission_config 表
     * 当套餐的返佣比例变更时，同步更新或新增 commission_config 表记录
     *
     * @param adminPackage 套餐信息
     * @author BlackJack
     * @date 2026-02-13
     */
    private void syncCommissionConfig(AdminPackage adminPackage) {
        if (adminPackage == null || adminPackage.getId() == null) {
            return;
        }

        Long packageId = adminPackage.getId().longValue();
        BigDecimal rebateRatio = adminPackage.getRebateRatio();

        // 查询是否已存在配置（会员套餐 config_type=1）
        CommissionConfig existingConfig = commissionConfigMapper.selectByPackageIdAndType(packageId, CommissionConfig.CONFIG_TYPE_MEMBER);

        LocalDateTime now = LocalDateTime.now();

        if (existingConfig != null) {
            // 更新现有配置
            existingConfig.setCommissionRate(rebateRatio != null ? rebateRatio : BigDecimal.ZERO);
            existingConfig.setStatus(adminPackage.getStatus() != null ? adminPackage.getStatus() : 1);
            existingConfig.setUpdateTime(now);
            commissionConfigMapper.updateById(existingConfig);
            log.info("同步更新 commission_config，packageId：{}，返佣比例：{}", packageId, rebateRatio);
        } else {
            // 新增配置
            CommissionConfig newConfig = new CommissionConfig();
            newConfig.setPackageId(packageId);
            newConfig.setCommissionRate(rebateRatio != null ? rebateRatio : BigDecimal.ZERO);
            newConfig.setConfigType(CommissionConfig.CONFIG_TYPE_MEMBER);
            newConfig.setStatus(adminPackage.getStatus() != null ? adminPackage.getStatus() : 1);
            newConfig.setCreateTime(now);
            newConfig.setUpdateTime(now);
            commissionConfigMapper.insert(newConfig);
            log.info("同步新增 commission_config，packageId：{}，返佣比例：{}", packageId, rebateRatio);
        }
    }
}
