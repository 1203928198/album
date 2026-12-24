package com.example.ht.config.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.config.entity.CustomerServiceInfo;
import com.example.ht.config.mapper.CustomerServiceInfoMapper;
import com.example.ht.config.service.CustomerServiceInfoService;
import com.example.ht.config.vo.CustomerServiceVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 客服信息服务实现类
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerServiceInfoServiceImpl extends ServiceImpl<CustomerServiceInfoMapper, CustomerServiceInfo>
        implements CustomerServiceInfoService {

    private final CustomerServiceInfoMapper customerServiceInfoMapper;

    @Override
    public List<CustomerServiceInfo> getEnabledList() {
        log.debug("查询启用的客服信息列表");
        return customerServiceInfoMapper.selectEnabledList();
    }

    @Override
    public List<CustomerServiceInfo> getAllList() {
        log.debug("查询所有客服信息列表");
        LambdaQueryWrapper<CustomerServiceInfo> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CustomerServiceInfo::getDeleted, 0)
                .orderByAsc(CustomerServiceInfo::getDisplayOrder);
        return customerServiceInfoMapper.selectList(wrapper);
    }

    @Override
    public List<CustomerServiceVO> getCustomerServiceForDisplay() {
        log.debug("获取前端展示的客服信息");
        List<CustomerServiceInfo> enabledList = getEnabledList();

        return enabledList.stream().map(this::convertToVO).collect(Collectors.toList());
    }

    private CustomerServiceVO convertToVO(CustomerServiceInfo info) {
        CustomerServiceVO vo = new CustomerServiceVO();
        vo.setId(info.getId());
        vo.setType(info.getType());
        vo.setName(info.getName());
        vo.setDisplayOrder(info.getDisplayOrder());

        // 根据类型设置不同的显示内容
        switch (info.getType()) {
            case "QQ":
                vo.setDisplayValue(info.getAccount());
                vo.setShowQrCode(false);
                vo.setActionLink(info.getQuickLink());
                vo.setActionText("QQ客服：" + info.getAccount());
                break;
            case "WECHAT":
                vo.setDisplayValue("点击放大二维码");
                vo.setShowQrCode(true);
                vo.setQrCodeUrl(info.getQrCodeUrl());
                vo.setQrCodeBase64(info.getQrCodeBase64());
                vo.setActionText("微信客服");
                break;
            case "QQ_GROUP":
                vo.setDisplayValue(info.getAccount());
                vo.setShowQrCode(false);
                vo.setActionLink(info.getQuickLink());
                vo.setActionText("QQ群：" + info.getAccount());
                break;
            default:
                vo.setDisplayValue(info.getAccount());
                vo.setShowQrCode(false);
                vo.setActionText(info.getName());
        }

        return vo;
    }

    @Override
    public CustomerServiceInfo getById(Long id) {
        log.debug("查询客服信息，id: {}", id);
        if (id == null) {
            throw new IllegalArgumentException("客服ID不能为空");
        }
        return customerServiceInfoMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addCustomerService(CustomerServiceInfo customerServiceInfo) {
        log.info("新增客服信息，type: {}", customerServiceInfo.getType());

        // 参数校验
        validateCustomerService(customerServiceInfo);

        // 🔧 修复：检查是否已存在相同类型的客服（未删除的）
        LambdaQueryWrapper<CustomerServiceInfo> checkWrapper = new LambdaQueryWrapper<>();
        checkWrapper.eq(CustomerServiceInfo::getType, customerServiceInfo.getType())
                .eq(CustomerServiceInfo::getDeleted, 0);

        Long existingCount = customerServiceInfoMapper.selectCount(checkWrapper);
        if (existingCount > 0) {
            throw new IllegalArgumentException("该类型的客服已存在，请勿重复添加");
        }

        // 设置默认值
        if (customerServiceInfo.getIsEnabled() == null) {
            customerServiceInfo.setIsEnabled(1);
        }
        if (customerServiceInfo.getDisplayOrder() == null) {
            customerServiceInfo.setDisplayOrder(0);
        }
        if (customerServiceInfo.getDeleted() == null) {
            customerServiceInfo.setDeleted(0);
        }

        customerServiceInfo.setCreatedTime(LocalDateTime.now());
        customerServiceInfo.setUpdatedTime(LocalDateTime.now());

        customerServiceInfoMapper.insert(customerServiceInfo);

        log.info("客服信息新增成功，id: {}", customerServiceInfo.getId());
        return customerServiceInfo.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateCustomerService(CustomerServiceInfo customerServiceInfo) {
        log.info("更新客服信息，id: {}, type: {}", customerServiceInfo.getId(), customerServiceInfo.getType());

        if (customerServiceInfo.getId() == null) {
            throw new IllegalArgumentException("客服ID不能为空");
        }

        // 参数校验
        validateCustomerService(customerServiceInfo);

        CustomerServiceInfo existing = getById(customerServiceInfo.getId());
        if (existing == null) {
            throw new IllegalArgumentException("客服信息不存在");
        }

        // 🔧 修复：更新时检查类型是否被其他记录使用
        if (!existing.getType().equals(customerServiceInfo.getType())) {
            LambdaQueryWrapper<CustomerServiceInfo> checkWrapper = new LambdaQueryWrapper<>();
            checkWrapper.eq(CustomerServiceInfo::getType, customerServiceInfo.getType())
                    .eq(CustomerServiceInfo::getDeleted, 0)
                    .ne(CustomerServiceInfo::getId, customerServiceInfo.getId());

            Long existingCount = customerServiceInfoMapper.selectCount(checkWrapper);
            if (existingCount > 0) {
                throw new IllegalArgumentException("该类型的客服已存在，无法修改为此类型");
            }
        }

        customerServiceInfo.setUpdatedTime(LocalDateTime.now());

        int updated = customerServiceInfoMapper.updateById(customerServiceInfo);
        boolean success = updated > 0;

        log.info("客服信息更新结果: {}", success);
        return success;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteCustomerService(Long id) {
        log.info("删除客服信息，id: {}", id);

        if (id == null) {
            throw new IllegalArgumentException("客服ID不能为空");
        }

        try {
            int result = customerServiceInfoMapper.deleteById(id);

            log.info("删除操作执行结果: {}", result);
            return result > 0;

        } catch (Exception e) {
            log.error("删除客服信息异常，id: {}", id, e);
            throw new RuntimeException("删除失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean toggleStatus(Long id, Boolean enabled) {
        log.info("{}客服信息，id: {}", enabled ? "启用" : "禁用", id);

        if (id == null) {
            throw new IllegalArgumentException("客服ID不能为空");
        }

        CustomerServiceInfo existing = getById(id);
        if (existing == null) {
            throw new IllegalArgumentException("客服信息不存在");
        }

        existing.setIsEnabled(enabled ? 1 : 0);
        existing.setUpdatedTime(LocalDateTime.now());

        int updated = customerServiceInfoMapper.updateById(existing);
        return updated > 0;
    }

    private void validateCustomerService(CustomerServiceInfo info) {
        if (!StringUtils.hasText(info.getType())) {
            throw new IllegalArgumentException("客服类型不能为空");
        }
        if (!StringUtils.hasText(info.getName())) {
            throw new IllegalArgumentException("客服名称不能为空");
        }

        // 🔧 修复：添加类型枚举值校验
        List<String> validTypes = Arrays.asList("QQ", "WECHAT", "QQ_GROUP");
        if (!validTypes.contains(info.getType())) {
            throw new IllegalArgumentException("客服类型必须是: QQ, WECHAT 或 QQ_GROUP");
        }

        // 根据类型校验必填字段
        switch (info.getType()) {
            case "QQ":
                if (!StringUtils.hasText(info.getAccount())) {
                    throw new IllegalArgumentException("QQ号不能为空");
                }
                // 🔧 修复：验证QQ号格式
                if (!info.getAccount().matches("\\d{5,12}")) {
                    throw new IllegalArgumentException("QQ号必须是5-12位数字");
                }
                break;
            case "WECHAT":
                if (!StringUtils.hasText(info.getQrCodeUrl()) && !StringUtils.hasText(info.getQrCodeBase64())) {
                    throw new IllegalArgumentException("微信二维码地址不能为空，请提供qrCodeUrl或qrCodeBase64");
                }
                break;
            case "QQ_GROUP":
                if (!StringUtils.hasText(info.getAccount())) {
                    throw new IllegalArgumentException("QQ群号不能为空");
                }
                // 🔧 修复：验证QQ群号格式
                if (!info.getAccount().matches("\\d{5,12}")) {
                    throw new IllegalArgumentException("QQ群号必须是5-12位数字");
                }
                break;
        }
    }
}