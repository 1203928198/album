package com.example.ht.region.service;

import com.example.ht.region.entity.SysRegion;

import java.util.List;

/**
 * 行政区划服务接口
 */
public interface SysRegionService {
    
    /**
     * 获取所有省份
     */
    List<SysRegion> getProvinces();
    
    /**
     * 根据省份代码获取城市列表
     */
    List<SysRegion> getCitiesByProvinceCode(String provinceCode);
    
    /**
     * 根据城市代码获取区县列表
     */
    List<SysRegion> getDistrictsByCityCode(String cityCode);
    
    /**
     * 根据代码获取行政区划信息
     */
    SysRegion getByCode(String code);
    
    /**
     * 搜索行政区划
     */
    List<SysRegion> searchRegions(String keyword);
    
    /**
     * 根据代码列表批量查询
     */
    List<SysRegion> getByCodes(List<String> codes);
    
    /**
     * 获取完整的行政区划路径（省-市-区）
     */
    String getFullRegionPath(String code);
}
