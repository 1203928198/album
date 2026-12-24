package com.example.ht.region.controller;

import com.example.ht.common.Result;
import com.example.ht.region.entity.SysRegion;
import com.example.ht.region.service.SysRegionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 行政区划控制器
 */
@RestController
@RequestMapping("/region")
@CrossOrigin(origins = "*")
public class SysRegionController {
    
    @Autowired
    private SysRegionService sysRegionService;
    
    /**
     * 获取所有省份
     */
    @GetMapping("/provinces")
    public Result<List<SysRegion>> getProvinces() {
        try {
            List<SysRegion> provinces = sysRegionService.getProvinces();
            return Result.success(provinces);
        } catch (Exception e) {
            return Result.error("获取省份列表失败: " + e.getMessage());
        }
    }
    
    /**
     * 根据省份代码获取城市列表
     */
    @GetMapping("/cities")
    public Result<List<SysRegion>> getCities(@RequestParam String parentCode) {
        try {
            List<SysRegion> cities = sysRegionService.getCitiesByProvinceCode(parentCode);
            return Result.success(cities);
        } catch (Exception e) {
            return Result.error("获取城市列表失败: " + e.getMessage());
        }
    }
    
    /**
     * 根据城市代码获取区县列表
     */
    @GetMapping("/districts")
    public Result<List<SysRegion>> getDistricts(@RequestParam String parentCode) {
        try {
            List<SysRegion> districts = sysRegionService.getDistrictsByCityCode(parentCode);
            return Result.success(districts);
        } catch (Exception e) {
            return Result.error("获取区县列表失败: " + e.getMessage());
        }
    }
    
    /**
     * 根据代码获取行政区划信息
     */
    @GetMapping("/{code}")
    public Result<SysRegion> getByCode(@PathVariable String code) {
        try {
            SysRegion region = sysRegionService.getByCode(code);
            if (region != null) {
                return Result.success(region);
            } else {
                return Result.error("未找到对应的行政区划");
            }
        } catch (Exception e) {
            return Result.error("获取行政区划信息失败: " + e.getMessage());
        }
    }
    
    /**
     * 搜索行政区划
     */
    @GetMapping("/search")
    public Result<List<SysRegion>> searchRegions(@RequestParam String keyword) {
        try {
            List<SysRegion> regions = sysRegionService.searchRegions(keyword);
            return Result.success(regions);
        } catch (Exception e) {
            return Result.error("搜索行政区划失败: " + e.getMessage());
        }
    }
    
    /**
     * 根据代码列表批量查询
     */
    @PostMapping("/batch")
    public Result<List<SysRegion>> getByCodes(@RequestBody List<String> codes) {
        try {
            List<SysRegion> regions = sysRegionService.getByCodes(codes);
            return Result.success(regions);
        } catch (Exception e) {
            return Result.error("批量查询行政区划失败: " + e.getMessage());
        }
    }
    
    /**
     * 获取完整的行政区划路径
     */
    @GetMapping("/path/{code}")
    public Result<String> getFullRegionPath(@PathVariable String code) {
        try {
            String path = sysRegionService.getFullRegionPath(code);
            return Result.success(path);
        } catch (Exception e) {
            return Result.error("获取行政区划路径失败: " + e.getMessage());
        }
    }
}
