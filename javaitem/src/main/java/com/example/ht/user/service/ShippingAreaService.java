package com.example.ht.user.service;

import com.example.ht.user.entity.ShippingArea;
import java.util.List;

public interface ShippingAreaService {
    List<ShippingArea> getAreasByTemplateId(Long templateId);

    ShippingArea getAreaById(Long areaId);

    Long createArea(Long templateId, ShippingArea area);

    boolean updateArea(Long areaId, ShippingArea area);

    boolean deleteArea(Long areaId);

    void deleteByTemplateId(Long templateId);
}