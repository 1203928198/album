package com.example.ht.membership.controller;

import com.example.ht.common.Result;
import com.example.ht.membership.dto.BenefitDefineDTO;
import com.example.ht.membership.service.BenefitService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

/**
 * 管理端权益管理控制器
 * 提供权益定义的CRUD操作API
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Slf4j
@RestController
@RequestMapping("/admin/benefits")
@RequiredArgsConstructor
@Tag(name = "AdminBenefit", description = "管理端权益管理")
@Validated
public class AdminBenefitController {

    private final BenefitService benefitService;

    /**
     * 获取权益列表
     *
     * @return 权益列表
     * @author BlackJack
     * @date 2026-01-12
     */
    @GetMapping
    @Operation(summary = "获取权益列表", description = "获取所有权益定义列表")
    public Result<List<BenefitDefineDTO>> listBenefits() {
        log.info("获取权益列表");
        List<BenefitDefineDTO> benefits = benefitService.listAllBenefits();
        return Result.success(benefits);
    }

    /**
     * 获取启用状态的权益列表
     *
     * @return 启用状态的权益列表
     * @author BlackJack
     * @date 2026-01-12
     */
    @GetMapping("/enabled")
    @Operation(summary = "获取启用状态的权益列表", description = "获取所有启用状态的权益定义列表")
    public Result<List<BenefitDefineDTO>> listEnabledBenefits() {
        log.info("获取启用状态的权益列表");
        List<BenefitDefineDTO> benefits = benefitService.listEnabledBenefits();
        return Result.success(benefits);
    }


    /**
     * 获取权益详情
     *
     * @param id 权益ID
     * @return 权益详情
     * @author BlackJack
     * @date 2026-01-12
     */
    @GetMapping("/{id}")
    @Operation(summary = "获取权益详情", description = "根据ID获取权益详情")
    public Result<BenefitDefineDTO> getBenefitById(
            @Parameter(description = "权益ID") @PathVariable Long id) {
        log.info("获取权益详情, id: {}", id);
        BenefitDefineDTO benefit = benefitService.getBenefitById(id);
        return Result.success(benefit);
    }

    /**
     * 创建权益
     *
     * @param dto 权益信息
     * @return 创建后的权益
     * @author BlackJack
     * @date 2026-01-12
     */
    @PostMapping
    @Operation(summary = "创建权益", description = "创建新的权益定义")
    public Result<BenefitDefineDTO> createBenefit(@Valid @RequestBody BenefitDefineDTO dto) {
        log.info("创建权益: {}", dto.getBenefitName());
        BenefitDefineDTO created = benefitService.createBenefit(dto);
        return Result.success(created);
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
    @PutMapping("/{id}")
    @Operation(summary = "更新权益", description = "更新权益定义")
    public Result<BenefitDefineDTO> updateBenefit(
            @Parameter(description = "权益ID") @PathVariable Long id,
            @Valid @RequestBody BenefitDefineDTO dto) {
        log.info("更新权益, id: {}", id);
        BenefitDefineDTO updated = benefitService.updateBenefit(id, dto);
        return Result.success(updated);
    }

    /**
     * 删除权益
     *
     * @param id 权益ID
     * @return 删除结果
     * @author BlackJack
     * @date 2026-01-12
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除权益", description = "删除权益定义（逻辑删除）")
    public Result<Void> deleteBenefit(
            @Parameter(description = "权益ID") @PathVariable Long id) {
        log.info("删除权益, id: {}", id);
        
        // 检查权益是否被套餐关联
        if (benefitService.isBenefitLinkedToPackage(id)) {
            int linkedCount = benefitService.countLinkedPackages(id);
            log.warn("权益已被 {} 个套餐关联, id: {}", linkedCount, id);
            // 仍然允许删除，但记录警告日志
        }
        
        benefitService.deleteBenefit(id);
        return Result.success();
    }

    /**
     * 检查权益是否被套餐关联
     *
     * @param id 权益ID
     * @return 关联信息
     * @author BlackJack
     * @date 2026-01-12
     */
    @GetMapping("/{id}/linked")
    @Operation(summary = "检查权益关联", description = "检查权益是否被套餐关联")
    public Result<BenefitLinkedInfo> checkBenefitLinked(
            @Parameter(description = "权益ID") @PathVariable Long id) {
        log.info("检查权益关联, id: {}", id);
        
        boolean isLinked = benefitService.isBenefitLinkedToPackage(id);
        int linkedCount = isLinked ? benefitService.countLinkedPackages(id) : 0;
        
        BenefitLinkedInfo info = new BenefitLinkedInfo();
        info.setLinked(isLinked);
        info.setLinkedCount(linkedCount);
        
        return Result.success(info);
    }

    /**
     * 权益关联信息DTO
     */
    @lombok.Data
    public static class BenefitLinkedInfo {
        /**
         * 是否被关联
         */
        private Boolean linked;
        
        /**
         * 关联的套餐数量
         */
        private Integer linkedCount;
    }
}
