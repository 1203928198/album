package com.example.ht.controller.admin;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.membership.dto.AgentPackageCreateDTO;
import com.example.ht.membership.dto.AgentPackageUpdateDTO;
import com.example.ht.membership.dto.AgentPackageVO;
import com.example.ht.membership.service.AgentPackageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

/**
 * 代理商套餐管理控制器
 *
 * @author ht
 * @since 2025-01-01
 * @update BlackJack 2026-01-12 迁移到membership模块服务
 */
@Slf4j
@RestController
@RequestMapping("/admin/package-card")
@RequiredArgsConstructor
@Tag(name = "Admin Agent Package Management", description = "管理后台代理商套餐管理接口")
public class AdminAgentPackageController {

    private final AgentPackageService agentPackageService;

    /**
     * 获取代理商套餐列表（分页）
     */
    @GetMapping("/data-list")
    @Operation(summary = "获取代理商套餐列表", description = "分页获取代理商套餐列表")
    public Result<PageResult<AgentPackageVO>> getAgentPackageList(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") Integer limit,
            @Parameter(description = "状态") @RequestParam(required = false) Integer status,
            @Parameter(description = "关键词") @RequestParam(required = false) String keyword) {

        log.info("管理员请求获取代理商套餐列表: page={}, limit={}", page, limit);

        try {
            PageResult<AgentPackageVO> result = agentPackageService.listAgentPackages(page, limit, status, keyword);
            return Result.success(200, "查询成功", result);
        } catch (Exception e) {
            log.error("获取代理商套餐列表失败", e);
            return Result.error(500, "获取代理商套餐列表失败：" + e.getMessage());
        }
    }

    /**
     * 创建代理商套餐
     */
    @PostMapping
    @Operation(summary = "创建代理商套餐", description = "创建新的代理商套餐")
    public Result<AgentPackageVO> createAgentPackage(@Valid @RequestBody AgentPackageCreateDTO dto) {
        log.info("管理员请求创建代理商套餐: {}", dto.getPackageName());

        try {
            AgentPackageVO result = agentPackageService.createAgentPackage(dto);
            return Result.success(200, "创建成功", result);
        } catch (Exception e) {
            log.error("创建代理商套餐失败", e);
            return Result.error(500, "创建失败：" + e.getMessage());
        }
    }

    /**
     * 更新代理商套餐
     */
    @PutMapping("/{id}")
    @Operation(summary = "更新代理商套餐", description = "更新代理商套餐信息")
    public Result<AgentPackageVO> updateAgentPackage(
            @Parameter(description = "套餐ID") @PathVariable Long id,
            @Valid @RequestBody AgentPackageUpdateDTO dto) {
        log.info("管理员请求更新代理商套餐: id={}", id);

        try {
            AgentPackageVO result = agentPackageService.updateAgentPackage(id, dto);
            return Result.success(200, "更新成功", result);
        } catch (Exception e) {
            log.error("更新代理商套餐失败: id={}", id, e);
            return Result.error(500, "更新失败：" + e.getMessage());
        }
    }

    /**
     * 删除代理商套餐
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除代理商套餐", description = "根据ID删除代理商套餐")
    public Result<Boolean> deleteAgentPackage(
            @Parameter(description = "套餐ID") @PathVariable Long id) {

        log.info("管理员请求删除代理商套餐: id={}", id);

        try {
            boolean success = agentPackageService.deleteAgentPackage(id);
            return Result.success(200, "删除成功", success);
        } catch (Exception e) {
            log.error("删除代理商套餐失败: id={}", id, e);
            return Result.error(500, "删除失败：" + e.getMessage());
        }
    }

    /**
     * 获取代理商套餐详情
     */
    @GetMapping("/{id}")
    @Operation(summary = "获取代理商套餐详情", description = "根据ID获取代理商套餐详情")
    public Result<AgentPackageVO> getAgentPackageDetail(
            @Parameter(description = "套餐ID") @PathVariable Long id) {

        log.info("管理员请求获取代理商套餐详情: id={}", id);

        try {
            AgentPackageVO result = agentPackageService.getAgentPackageById(id);
            return Result.success(200, "查询成功", result);
        } catch (Exception e) {
            log.error("获取代理商套餐详情失败: id={}", id, e);
            return Result.error(500, "查询失败：" + e.getMessage());
        }
    }

    /**
     * 切换代理商套餐状态
     */
    @PutMapping("/{id}/status")
    @Operation(summary = "切换代理商套餐状态", description = "启用或禁用代理商套餐")
    public Result<Boolean> toggleStatus(
            @Parameter(description = "套餐ID") @PathVariable Long id,
            @Parameter(description = "状态：0=禁用，1=启用") @RequestParam Integer status) {

        log.info("管理员请求切换代理商套餐状态: id={}, status={}", id, status);

        try {
            boolean success = agentPackageService.toggleAgentPackageStatus(id, status);
            return Result.success(200, "操作成功", success);
        } catch (Exception e) {
            log.error("切换代理商套餐状态失败: id={}", id, e);
            return Result.error(500, "操作失败：" + e.getMessage());
        }
    }
}
