package com.example.ht.membership.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.ErrorCode;
import com.example.ht.exception.BusinessException;
import com.example.ht.membership.dto.BenefitDefineDTO;
import com.example.ht.membership.dto.PackageBenefitDTO;
import com.example.ht.membership.entity.MembershipBenefitDefine;
import com.example.ht.membership.entity.MembershipPackageBenefit;
import com.example.ht.membership.mapper.MembershipBenefitDefineMapper;
import com.example.ht.membership.mapper.MembershipPackageBenefitMapper;
import com.example.ht.membership.service.BenefitService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 权益管理服务实现类
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BenefitServiceImpl implements BenefitService {

    private final MembershipBenefitDefineMapper benefitDefineMapper;
    private final MembershipPackageBenefitMapper packageBenefitMapper;

    /**
     * 获取所有权益列表
     *
     * @return 权益列表
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public List<BenefitDefineDTO> listAllBenefits() {
        log.info("获取所有权益列表");
        
        LambdaQueryWrapper<MembershipBenefitDefine> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(MembershipBenefitDefine::getSortOrder)
               .orderByDesc(MembershipBenefitDefine::getCreateTime);
        
        List<MembershipBenefitDefine> entities = benefitDefineMapper.selectList(wrapper);
        return convertToDTO(entities);
    }

    /**
     * 获取启用状态的权益列表
     *
     * @return 启用状态的权益列表
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public List<BenefitDefineDTO> listEnabledBenefits() {
        log.info("获取启用状态的权益列表");
        
        LambdaQueryWrapper<MembershipBenefitDefine> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MembershipBenefitDefine::getStatus, MembershipBenefitDefine.STATUS_ENABLED)
               .orderByAsc(MembershipBenefitDefine::getSortOrder)
               .orderByDesc(MembershipBenefitDefine::getCreateTime);
        
        List<MembershipBenefitDefine> entities = benefitDefineMapper.selectList(wrapper);
        return convertToDTO(entities);
    }

    /**
     * 根据ID获取权益详情
     *
     * @param id 权益ID
     * @return 权益详情
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public BenefitDefineDTO getBenefitById(Long id) {
        log.info("获取权益详情, id: {}", id);
        
        MembershipBenefitDefine entity = benefitDefineMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "权益不存在");
        }
        
        return convertToDTO(entity);
    }


    /**
     * 创建权益
     *
     * @param dto 权益信息
     * @return 创建后的权益（包含ID）
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public BenefitDefineDTO createBenefit(BenefitDefineDTO dto) {
        log.info("创建权益: {}", dto.getBenefitName());
        
        // 检查权益名称是否重复
        LambdaQueryWrapper<MembershipBenefitDefine> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MembershipBenefitDefine::getBenefitName, dto.getBenefitName());
        if (benefitDefineMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "权益名称已存在");
        }
        
        MembershipBenefitDefine entity = new MembershipBenefitDefine();
        BeanUtils.copyProperties(dto, entity);
        
        // 设置默认值
        if (entity.getSortOrder() == null) {
            entity.setSortOrder(0);
        }
        if (entity.getStatus() == null) {
            entity.setStatus(MembershipBenefitDefine.STATUS_ENABLED);
        }
        entity.setDeleted(0);
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateTime(LocalDateTime.now());
        
        benefitDefineMapper.insert(entity);
        log.info("权益创建成功, id: {}", entity.getId());
        
        return convertToDTO(entity);
    }

    /**
     * 更新权益
     *
     * @param id 权益ID
     * @param dto 权益信息
     * @return 更新后的权益
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public BenefitDefineDTO updateBenefit(Long id, BenefitDefineDTO dto) {
        log.info("更新权益, id: {}", id);
        
        MembershipBenefitDefine entity = benefitDefineMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "权益不存在");
        }
        
        // 检查权益名称是否重复（排除自身）
        if (dto.getBenefitName() != null && !dto.getBenefitName().equals(entity.getBenefitName())) {
            LambdaQueryWrapper<MembershipBenefitDefine> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(MembershipBenefitDefine::getBenefitName, dto.getBenefitName())
                   .ne(MembershipBenefitDefine::getId, id);
            if (benefitDefineMapper.selectCount(wrapper) > 0) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "权益名称已存在");
            }
        }
        
        // 更新字段
        if (dto.getBenefitName() != null) {
            entity.setBenefitName(dto.getBenefitName());
        }
        if (dto.getBenefitDesc() != null) {
            entity.setBenefitDesc(dto.getBenefitDesc());
        }
        if (dto.getBenefitIcon() != null) {
            entity.setBenefitIcon(dto.getBenefitIcon());
        }
        if (dto.getPagePaths() != null) {
            entity.setPagePaths(dto.getPagePaths());
        }
        if (dto.getApiPaths() != null) {
            entity.setApiPaths(dto.getApiPaths());
        }
        if (dto.getSortOrder() != null) {
            entity.setSortOrder(dto.getSortOrder());
        }
        if (dto.getStatus() != null) {
            entity.setStatus(dto.getStatus());
        }
        entity.setUpdateTime(LocalDateTime.now());
        
        benefitDefineMapper.updateById(entity);
        log.info("权益更新成功, id: {}", id);
        
        return convertToDTO(entity);
    }

    /**
     * 删除权益（逻辑删除）
     *
     * @param id 权益ID
     * @return 是否删除成功
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteBenefit(Long id) {
        log.info("删除权益, id: {}", id);
        
        MembershipBenefitDefine entity = benefitDefineMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "权益不存在");
        }
        
        // 逻辑删除
        int rows = benefitDefineMapper.deleteById(id);
        log.info("权益删除成功, id: {}", id);
        
        return rows > 0;
    }


    /**
     * 根据套餐ID查询权益列表
     *
     * @param packageId 套餐ID
     * @return 套餐包含的权益列表
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public List<PackageBenefitDTO> listBenefitsByPackageId(Long packageId) {
        log.info("根据套餐ID查询权益列表, packageId: {}", packageId);
        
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
     * 检查权益是否被套餐关联
     *
     * @param benefitId 权益ID
     * @return 是否被关联
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public boolean isBenefitLinkedToPackage(Long benefitId) {
        return countLinkedPackages(benefitId) > 0;
    }

    /**
     * 获取关联指定权益的套餐数量
     *
     * @param benefitId 权益ID
     * @return 关联的套餐数量
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public int countLinkedPackages(Long benefitId) {
        log.info("查询权益关联的套餐数量, benefitId: {}", benefitId);
        
        LambdaQueryWrapper<MembershipPackageBenefit> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MembershipPackageBenefit::getBenefitId, benefitId);
        
        return Math.toIntExact(packageBenefitMapper.selectCount(wrapper));
    }

    /**
     * 将实体列表转换为DTO列表
     *
     * @param entities 实体列表
     * @return DTO列表
     * @author BlackJack
     * @date 2026-01-12
     */
    private List<BenefitDefineDTO> convertToDTO(List<MembershipBenefitDefine> entities) {
        return entities.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * 将实体转换为DTO
     *
     * @param entity 实体
     * @return DTO
     * @author BlackJack
     * @date 2026-01-12
     */
    private BenefitDefineDTO convertToDTO(MembershipBenefitDefine entity) {
        BenefitDefineDTO dto = new BenefitDefineDTO();
        BeanUtils.copyProperties(entity, dto);
        return dto;
    }
}
