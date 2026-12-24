package com.example.ht.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.ht.user.entity.PickupPoint;
import com.example.ht.user.mapper.PickupPointMapper;
import com.example.ht.user.service.PickupPointService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class PickupPointServiceImpl implements PickupPointService {

    private final PickupPointMapper pickupPointMapper;

    @Override
    public List<PickupPoint> listByUserId(Long userId) {
        LambdaQueryWrapper<PickupPoint> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PickupPoint::getUserId, userId)
                .eq(PickupPoint::getDeleted, 0)
                .orderByDesc(PickupPoint::getIsDefault)
                .orderByDesc(PickupPoint::getCreateTime);
        return pickupPointMapper.selectList(wrapper);
    }

    @Override
    public PickupPoint getByIdAndUser(Long userId, Long id) {
        LambdaQueryWrapper<PickupPoint> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PickupPoint::getId, id)
                .eq(PickupPoint::getUserId, userId)
                .eq(PickupPoint::getDeleted, 0);
        return pickupPointMapper.selectOne(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(Long userId, PickupPoint point) {
        if (Boolean.TRUE.equals(isDefaultOf(point))) {
            clearDefault(userId);
        }
        point.setId(null);
        point.setUserId(userId);
        // 核销码仅系统生成，忽略客户端传入
        point.setVerifyCode(generateVerifyCode());
        if (point.getWarehouseName() == null || point.getWarehouseName().trim().isEmpty()) {
            point.setWarehouseName(point.getName());
        }
        if (point.getBusinessHours() == null || point.getBusinessHours().trim().isEmpty()) {
            point.setBusinessHours("00:00-23:59");
        }
        point.setCreateTime(LocalDateTime.now());
        point.setUpdateTime(LocalDateTime.now());
        pickupPointMapper.insert(point);
        return point.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean update(Long userId, Long id, PickupPoint point) {
        PickupPoint existing = getByIdAndUser(userId, id);
        if (existing == null) {
            return false;
        }
        if (Boolean.TRUE.equals(isDefaultOf(point))) {
            clearDefault(userId);
        }
        existing.setName(point.getName());
        existing.setWarehouseName(point.getWarehouseName() != null && !point.getWarehouseName().trim().isEmpty()
                ? point.getWarehouseName().trim() : point.getName());
        // 核销码只读：仅在缺失时补生成，不接受前端改写
        if (existing.getVerifyCode() == null || existing.getVerifyCode().trim().isEmpty()) {
            existing.setVerifyCode(generateVerifyCode());
        }
        existing.setPhone(point.getPhone());
        existing.setContactNickname(point.getContactNickname());
        existing.setProvince(point.getProvince());
        existing.setCity(point.getCity());
        existing.setArea(point.getArea());
        existing.setAddress(point.getAddress());
        existing.setLatitude(point.getLatitude());
        existing.setLongitude(point.getLongitude());
        existing.setBusinessHours(
                point.getBusinessHours() == null || point.getBusinessHours().trim().isEmpty()
                        ? "00:00-23:59" : point.getBusinessHours().trim());
        existing.setRemark(point.getRemark());
        existing.setImageUrl(point.getImageUrl());
        existing.setIsDefault(Integer.valueOf(1).equals(point.getIsDefault()) ? 1 : 0);
        existing.setUpdateTime(LocalDateTime.now());
        return pickupPointMapper.updateById(existing) > 0;
    }

    private String generateVerifyCode() {
        // 6位数字核销码
        int n = (int) (Math.random() * 900000) + 100000;
        return String.valueOf(n);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long userId, Long id) {
        PickupPoint existing = getByIdAndUser(userId, id);
        if (existing == null) {
            return false;
        }
        return pickupPointMapper.deleteById(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean setDefault(Long userId, Long id) {
        PickupPoint existing = getByIdAndUser(userId, id);
        if (existing == null) {
            return false;
        }
        clearDefault(userId);
        LambdaUpdateWrapper<PickupPoint> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PickupPoint::getId, id)
                .eq(PickupPoint::getUserId, userId)
                .set(PickupPoint::getIsDefault, 1)
                .set(PickupPoint::getUpdateTime, LocalDateTime.now());
        return pickupPointMapper.update(null, wrapper) > 0;
    }

    private void clearDefault(Long userId) {
        LambdaUpdateWrapper<PickupPoint> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PickupPoint::getUserId, userId)
                .eq(PickupPoint::getIsDefault, 1)
                .set(PickupPoint::getIsDefault, 0)
                .set(PickupPoint::getUpdateTime, LocalDateTime.now());
        pickupPointMapper.update(null, wrapper);
    }

    private Boolean isDefaultOf(PickupPoint point) {
        return point != null && Integer.valueOf(1).equals(point.getIsDefault());
    }
}