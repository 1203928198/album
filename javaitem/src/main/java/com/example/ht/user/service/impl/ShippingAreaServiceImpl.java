package com.example.ht.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.user.entity.ShippingArea;
import com.example.ht.user.mapper.ShippingAreaMapper;
import com.example.ht.user.service.ShippingAreaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ShippingAreaServiceImpl implements ShippingAreaService {

    private final ShippingAreaMapper shippingAreaMapper;

    @Override
    public List<ShippingArea> getAreasByTemplateId(Long templateId) {
        log.debug("获取运费区域列表，templateId: {}", templateId);

        LambdaQueryWrapper<ShippingArea> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(ShippingArea::getTemplateId, templateId)
                .eq(ShippingArea::getDeleted, 0)
                .orderByAsc(ShippingArea::getSortOrder)
                .orderByAsc(ShippingArea::getCreateTime);

        return shippingAreaMapper.selectList(queryWrapper);
    }

    @Override
    public ShippingArea getAreaById(Long areaId) {
        log.debug("获取运费区域详情，areaId: {}", areaId);

        LambdaQueryWrapper<ShippingArea> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(ShippingArea::getId, areaId)
                .eq(ShippingArea::getDeleted, 0);

        return shippingAreaMapper.selectOne(queryWrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createArea(Long templateId, ShippingArea area) {
        log.info("创建运费区域，templateId: {}, area: {}", templateId, area);

        area.setTemplateId(templateId);
        area.setCreateTime(LocalDateTime.now());
        area.setUpdateTime(LocalDateTime.now());

        shippingAreaMapper.insert(area);

        log.info("运费区域创建成功，areaId: {}", area.getId());
        return area.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateArea(Long areaId, ShippingArea area) {
        log.info("更新运费区域，areaId: {}, area: {}", areaId, area);

        ShippingArea existing = getAreaById(areaId);
        if (existing == null) {
            log.warn("运费区域不存在，areaId: {}", areaId);
            return false;
        }

        existing.setName(area.getName());
        existing.setProvinces(area.getProvinces());
        existing.setType(area.getType());
        existing.setFixedPrice(area.getFixedPrice());
        existing.setFreeThreshold(area.getFreeThreshold());
        existing.setConditionFree(area.getConditionFree());
        existing.setMaxQuantity(area.getMaxQuantity());
        existing.setBaseFee(area.getBaseFee());
        existing.setAddQuantity(area.getAddQuantity());
        existing.setAddFee(area.getAddFee());
        existing.setMaxWeight(area.getMaxWeight());
        existing.setAddWeight(area.getAddWeight());
        existing.setUpdateTime(LocalDateTime.now());

        int updated = shippingAreaMapper.updateById(existing);
        return updated > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteArea(Long areaId) {
        log.info("删除运费区域，areaId: {}", areaId);

        ShippingArea existing = getAreaById(areaId);
        if (existing == null) {
            log.warn("运费区域不存在，areaId: {}", areaId);
            return false;
        }

        int deleted = shippingAreaMapper.deleteById(areaId);
        return deleted > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteByTemplateId(Long templateId) {
        log.info("删除模板下所有运费区域，templateId: {}", templateId);
        shippingAreaMapper.deleteByTemplateId(templateId);
    }
}