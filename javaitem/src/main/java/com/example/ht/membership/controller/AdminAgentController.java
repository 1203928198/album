package com.example.ht.membership.controller;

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
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

/**
 * 管理端代理商套餐管理控制器
 * 提供代理商套餐的CRUD操作和功能开关管理API
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Slf4j
@RestController
@RequestMapping("/admin/agent")
@RequiredArgsConstructor
@Tag(name = "AdminAgent", description = "管理端代理商套餐管理")
@Validated
public class AdminAgentController {

    private final AgentPackageService agentPackageService;

    /**
     * 获取代理商套餐列表（分页）
     *
     * @param page 页码
     * @param pageSize 每页数量
     * @param status 状态（可选）
     * @param keyword 关键词（可选）
     * @return 分页结果
     * @author BlackJack
     * @date 2026-01-12
     */
    @GetMapping("/packages")
    @Operation(summary = "获取代理商套餐列表", description = "分页获取代理商套餐列表")
    public Result<PageResult<AgentPackageVO>> listAgentPackages(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") Integer pageSize,
            @Parameter(description = "状态") @RequestParam(required = false) Integer status,
            @Parameter(description = "关键词") @RequestParam(required = false) String keyword) {
        log.info("获取代理商套餐列表, page: {}, pageSize: {}, status: {}, keyword: {}", 
                page, pageSize, status, keyword);
        PageResult<AgentPackageVO> result = agentPackageService.listAgentPackages(page, pageSize, status, keyword);
        return Result.success(result);
    }


    /**
     * 获取所有启用状态的代理商套餐列表
     *
     * @return 启用状态的代理商套餐列表
     * @author BlackJack
     * @date 2026-01-12
     */
    @GetMapping("/packages/enabled")
    @Operation(summary = "获取启用状态的代理商套餐列表", description = "获取所有启用状态的代理商套餐列表")
    public Result<List<AgentPackageVO>> listEnabledAgentPackages() {
        log.info("获取启用状态的代理商套餐列表");
        List<AgentPackageVO> packages = agentPackageService.listEnabledAgentPackages();
        return Result.success(packages);
    }

    /**
     * 获取代理商套餐详情
     *
     * @param id 套餐ID
     * @return 套餐详情
     * @author BlackJack
     * @date 2026-01-12
     */
    @GetMapping("/packages/{id}")
    @Operation(summary = "获取代理商套餐详情", description = "根据ID获取代理商套餐详情")
    public Result<AgentPackageVO> getAgentPackageById(
            @Parameter(description = "套餐ID") @PathVariable Long id) {
        log.info("获取代理商套餐详情, id: {}", id);
        AgentPackageVO packageVO = agentPackageService.getAgentPackageById(id);
        return Result.success(packageVO);
    }

    /**
     * 创建代理商套餐
     *
     * @param dto 创建参数
     * @return 创建后的套餐
     * @author BlackJack
     * @date 2026-01-12
     */
    @PostMapping("/packages")
    @Operation(summary = "创建代理商套餐", description = "创建新的代理商套餐")
    public Result<AgentPackageVO> createAgentPackage(@Valid @RequestBody AgentPackageCreateDTO dto) {
        log.info("创建代理商套餐: {}", dto.getPackageName());
        AgentPackageVO created = agentPackageService.createAgentPackage(dto);
        return Result.success(created);
    }

    /**
     * 更新代理商套餐
     *
     * @param id 套餐ID
     * @param dto 更新参数
     * @return 更新后的套餐
     * @author BlackJack
     * @date 2026-01-12
     */
    @PutMapping("/packages/{id}")
    @Operation(summary = "更新代理商套餐", description = "更新代理商套餐信息")
    public Result<AgentPackageVO> updateAgentPackage(
            @Parameter(description = "套餐ID") @PathVariable Long id,
            @Valid @RequestBody AgentPackageUpdateDTO dto) {
        log.info("更新代理商套餐, id: {}", id);
        AgentPackageVO updated = agentPackageService.updateAgentPackage(id, dto);
        return Result.success(updated);
    }

    /**
     * 删除代理商套餐
     *
     * @param id 套餐ID
     * @return 删除结果
     * @author BlackJack
     * @date 2026-01-12
     */
    @DeleteMapping("/packages/{id}")
    @Operation(summary = "删除代理商套餐", description = "删除代理商套餐（逻辑删除）")
    public Result<Void> deleteAgentPackage(
            @Parameter(description = "套餐ID") @PathVariable Long id) {
        log.info("删除代理商套餐, id: {}", id);
        agentPackageService.deleteAgentPackage(id);
        return Result.success();
    }


    /**
     * 切换代理商套餐状态
     *
     * @param id 套餐ID
     * @param status 新状态
     * @return 切换结果
     * @author BlackJack
     * @date 2026-01-12
     */
    @PutMapping("/packages/{id}/status")
    @Operation(summary = "切换代理商套餐状态", description = "切换代理商套餐的启用/禁用状态")
    public Result<Void> toggleAgentPackageStatus(
            @Parameter(description = "套餐ID") @PathVariable Long id,
            @Parameter(description = "新状态") @RequestParam Integer status) {
        log.info("切换代理商套餐状态, id: {}, status: {}", id, status);
        agentPackageService.toggleAgentPackageStatus(id, status);
        return Result.success();
    }

    /**
     * 获取代理商功能状态
     *
     * @return 功能状态
     * @author BlackJack
     * @date 2026-01-12
     */
    @GetMapping("/status")
    @Operation(summary = "获取代理商功能状态", description = "获取代理商功能是否启用")
    public Result<AgentStatusVO> getAgentStatus() {
        log.info("获取代理商功能状态");
        boolean enabled = agentPackageService.isAgentEnabled();
        AgentStatusVO vo = new AgentStatusVO();
        vo.setEnabled(enabled);
        vo.setMessage(enabled ? "代理商功能已启用" : "代理商功能已禁用");
        return Result.success(vo);
    }

    /**
     * 切换代理商功能开关
     *
     * @param enabled 是否启用
     * @return 切换结果
     * @author BlackJack
     * @date 2026-01-12
     */
    @PutMapping("/status")
    @Operation(summary = "切换代理商功能开关", description = "切换代理商功能的启用/禁用状态")
    public Result<Void> toggleAgentEnabled(
            @Parameter(description = "是否启用") @RequestParam Boolean enabled) {
        log.info("切换代理商功能开关, enabled: {}", enabled);
        agentPackageService.toggleAgentEnabled(enabled);
        return Result.success();
    }

    // ==================== 代理商卡密生成 ====================

    /**
     * 生成代理商卡密
     *
     * @param agentPackageId 代理商套餐ID
     * @param quantity 生成数量
     * @return 生成数量
     * @author BlackJack
     * @date 2026-02-15
     */
    @PostMapping("/cards/generate")
    @Operation(summary = "生成代理商卡密", description = "为指定代理商套餐生成卡密")
    public Result<Integer> generateAgentCards(
            @Parameter(description = "代理商套餐ID") @RequestParam Long agentPackageId,
            @Parameter(description = "生成数量") @RequestParam Integer quantity) {
        log.info("生成代理商卡密, agentPackageId: {}, quantity: {}", agentPackageId, quantity);
        int count = agentPackageService.generateAgentCards(agentPackageId, quantity);
        return Result.success(count);
    }

    /**
     * 代理商功能状态VO
     */
    @lombok.Data
    public static class AgentStatusVO {
        /**
         * 是否启用
         */
        private Boolean enabled;
        
        /**
         * 状态消息
         */
        private String message;
    }
}
