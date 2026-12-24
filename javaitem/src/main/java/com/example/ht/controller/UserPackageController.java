package com.example.ht.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.Result;
import com.example.ht.newdata.entity.AdminPackage;
import com.example.ht.newdata.service.AdminPackageService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping({"/package", "/api/package"})
@Tag(name = "Package", description = "钱包管理")
@RequiredArgsConstructor
@Validated
@Slf4j
public class UserPackageController {

    private final AdminPackageService adminPackageService;

    @RequestMapping("/all")
    public Result<List<AdminPackage>> getPackageList() {
        log.info("========== 开始查询所有启用的套餐 ==========");
        
        try {
            LambdaQueryWrapper<AdminPackage> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(AdminPackage::getStatus, 1)
                   .orderByAsc(AdminPackage::getPrice);
            
            List<AdminPackage> packages = adminPackageService.list(wrapper);
            
            log.info("✅ 查询成功，套餐数量: {}", packages.size());
            
            if (packages.isEmpty()) {
                log.warn("⚠️ 数据库中没有启用的套餐数据！请检查 admin_package 表");
            } else {
                packages.forEach(pkg -> {
                    log.info("📦 套餐: id={}, name={}, price={}, validDays={}, status={}", 
                        pkg.getId(), pkg.getPackageName(), pkg.getPrice(), 
                        pkg.getValidDays(), pkg.getStatus());
                });
            }
            
            log.info("========== 查询完成 ==========");
            return Result.success(packages);
            
        } catch (Exception e) {
            log.error("❌ 查询套餐失败", e);
            return Result.error("查询套餐失败: " + e.getMessage());
        }
    }




}
