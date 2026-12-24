package com.example.ht.region.service.impl;

import com.example.ht.region.entity.SysRegion;
import com.example.ht.region.mapper.SysRegionMapper;
import com.example.ht.region.service.SysRegionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 行政区划服务实现类
 * @author Truman
 */
@Service
public class SysRegionServiceImpl implements SysRegionService {
    
    @Autowired
    private SysRegionMapper sysRegionMapper;
    
    @Override
    @Cacheable(value = "region", key = "'provinces'")
    public List<SysRegion> getProvinces() {
        return sysRegionMapper.selectByLevel(1);
    }
    
    @Override
    @Cacheable(value = "region", key = "'cities:' + #provinceCode")
    public List<SysRegion> getCitiesByProvinceCode(String provinceCode) {
        return sysRegionMapper.selectByParentCode(provinceCode);
    }
    
    @Override
    @Cacheable(value = "region", key = "'districts:' + #cityCode")
    public List<SysRegion> getDistrictsByCityCode(String cityCode) {
        return sysRegionMapper.selectByParentCode(cityCode);
    }
    
    @Override
    @Cacheable(value = "region", key = "'region:' + #code")
    public SysRegion getByCode(String code) {
        return sysRegionMapper.selectByCode(code);
    }
    
    @Override
    public List<SysRegion> searchRegions(String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) {
            return new ArrayList<>();
        }
        return sysRegionMapper.searchByName(keyword.trim());
    }
    
    @Override
    @Cacheable(value = "region", key = "'codes:' + #codes.hashCode()")
    public List<SysRegion> getByCodes(List<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return new ArrayList<>();
        }
        return sysRegionMapper.selectByCodes(codes);
    }
    
    @Override
    public String getFullRegionPath(String code) {
        if (code == null || code.trim().isEmpty()) {
            return "";
        }
        
        SysRegion region = getByCode(code);
        if (region == null) {
            return "";
        }
        
        List<String> path = new ArrayList<>();
        path.add(region.getName());
        
        // 向上查找父级
        String parentCode = region.getParentCode();
        while (parentCode != null && !parentCode.trim().isEmpty()) {
            SysRegion parent = getByCode(parentCode);
            if (parent != null) {
                path.add(0, parent.getName());
                parentCode = parent.getParentCode();
            } else {
                break;
            }
        }
        
        return String.join("-", path);
    }
}
