package com.example.ht.newdata.controller;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.common.MpProductIdSupport;
import com.example.ht.doc.entity.SysDoc;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.membership.dto.PackageBenefitDTO;
import com.example.ht.newdata.dto.AdminPackageDTO;
import com.example.ht.newdata.dto.PackageLevelUpdateDTO;
import com.example.ht.newdata.entity.AdminPackage;
import com.example.ht.newdata.service.AdminPackageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.NotNull;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 套餐信息管理控制器
 *
 * @author ht
 * @update BlackJack 2026-01-12 增加权益配置相关接口
 */
@Slf4j
@RestController
@RequestMapping("/admin/package")
@RequiredArgsConstructor
@Tag(name = "AdminPackage", description = "套餐信息管理接口")
@Validated
public class AdminPackageController {

    private final AdminPackageService packageService;
    private final SysDocService sysDocService;

    @GetMapping("/list")
    @Operation(summary = "分页查询套餐列表")
    public Result<PageResult<AdminPackageDTO>> getPackageList(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) Integer status) {
        log.info("查询套餐列表，页码：{}，每页数量：{}，状态：{}", page, pageSize, status);
        PageResult<AdminPackage> result = packageService.getPackageList(page, pageSize, status);
        
        // 转换为DTO并附加权益信息
        List<AdminPackageDTO> dtoList = result.getItems().stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
        
        PageResult<AdminPackageDTO> dtoResult = new PageResult<>(
                dtoList, result.getTotal(), result.getSize(), result.getPage());
        
        return Result.success(dtoResult);
    }

    @GetMapping("/detail/{id}")
    @Operation(summary = "根据ID查询套餐详情（包含权益）")
    public Result<AdminPackageDTO> getPackageDetail(
            @Parameter(description = "套餐ID") @PathVariable @NotNull Integer id) {
        log.info("查询套餐详情，ID：{}", id);
        AdminPackage adminPackage = packageService.getById(id);
        if (adminPackage == null) {
            return Result.error(404, "套餐不存在");
        }
        return Result.success(convertToDTO(adminPackage));
    }

    @GetMapping("/by-status/{status}")
    @Operation(summary = "根据状态查询套餐列表")
    public Result<List<AdminPackage>> getByStatus(@PathVariable @NotNull Integer status) {
        log.info("根据状态查询套餐列表，状态：{}", status);
        List<AdminPackage> list = packageService.getByStatus(status);
        return Result.success(list);
    }

    @GetMapping("/by-name")
    @Operation(summary = "根据套餐名称查询套餐")
    public Result<AdminPackage> getByPackageName(@RequestParam @NotNull String packageName) {
        log.info("根据套餐名称查询套餐，名称：{}", packageName);
        AdminPackage adminPackage = packageService.getByPackageName(packageName);
        if (adminPackage == null) {
            return Result.error(404, "套餐不存在");
        }
        return Result.success(adminPackage);
    }

    @PostMapping
    @Operation(summary = "添加套餐（支持权益配置）")
    public Result<AdminPackageDTO> addPackage(@Valid @RequestBody AdminPackageDTO dto) {
        log.info("添加套餐，名称：{}，道具ID：{}", dto.getPackageName(), dto.getMpProductId());
        
        AdminPackage adminPackage = convertToEntity(dto);
        AdminPackage saved = packageService.savePackageWithBenefits(adminPackage, dto.getBenefits());
        
        return Result.success(convertToDTO(saved));
    }

    @PutMapping
    @Operation(summary = "更新套餐（支持权益配置）")
    public Result<AdminPackageDTO> updatePackage(@Valid @RequestBody AdminPackageDTO dto) {
        log.info("更新套餐，ID：{}，道具ID：{}", dto.getId(), dto.getMpProductId());
        
        if (dto.getId() == null) {
            return Result.error(400, "套餐ID不能为空");
        }
        
        AdminPackage adminPackage = convertToEntity(dto);
        AdminPackage updated = packageService.updatePackageWithBenefits(adminPackage, dto.getBenefits());

        // 道具ID 单独处理：唯一索引 + 允许清空，不能靠上面那次 updateById
        // （updateById 忽略 null，"清空"写不进去；空串又会在唯一索引上互相冲突 → 统一走 NULL）
        String mpProductId = MpProductIdSupport.trimToNull(dto.getMpProductId());
        packageService.updateMpProductId(dto.getId(), mpProductId);
        // 回填到返回体，页面保存后能立刻看到最新值
        updated.setMpProductId(mpProductId);

        return Result.success(convertToDTO(updated));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除套餐")
    public Result<Boolean> deletePackage(@PathVariable @NotNull Integer id) {
        log.info("删除套餐，ID：{}", id);
        boolean success = packageService.deletePackage(id);
        return success ? Result.success(true) : Result.error(500, "删除失败");
    }

    /**
     * 获取套餐的权益列表
     *
     * @param id 套餐ID
     * @return 权益列表
     * @author BlackJack
     * @date 2026-01-12
     */
    @GetMapping("/{id}/benefits")
    @Operation(summary = "获取套餐权益列表", description = "获取指定套餐的权益配置列表")
    public Result<List<PackageBenefitDTO>> getPackageBenefits(
            @Parameter(description = "套餐ID") @PathVariable @NotNull Integer id) {
        log.info("获取套餐权益列表，ID：{}", id);
        List<PackageBenefitDTO> benefits = packageService.getPackageBenefits(id.longValue());
        return Result.success(benefits);
    }

    /**
     * 更新套餐状态
     *
     * @param id 套餐ID
     * @param status 状态：0-禁用，1-启用
     * @return 操作结果
     * @author BlackJack
     * @date 2026-01-12
     */
    @PutMapping("/{id}/status")
    @Operation(summary = "更新套餐状态", description = "启用或禁用指定套餐")
    public Result<Boolean> updatePackageStatus(
            @Parameter(description = "套餐ID") @PathVariable @NotNull Integer id,
            @Parameter(description = "状态：0-禁用，1-启用") @RequestParam @NotNull Integer status) {
        log.info("更新套餐状态，ID：{}，状态：{}", id, status);
        boolean success = packageService.updateStatus(id, status);
        return success ? Result.success(true) : Result.error(500, "更新状态失败");
    }

    /**
     * 更新套餐等级
     *
     * @param id 套餐ID
     * @param dto 等级更新请求
     * @return 操作结果
     * @author BlackJack
     * @date 2026-01-15
     */
    @PatchMapping("/{id}/level")
    @Operation(summary = "更新套餐等级", description = "更新指定套餐的等级值")
    public Result<Boolean> updatePackageLevel(
            @Parameter(description = "套餐ID") @PathVariable @NotNull Integer id,
            @Valid @RequestBody PackageLevelUpdateDTO dto) {
        log.info("更新套餐等级，ID：{}，等级：{}", id, dto.getLevel());
        
        // 检查套餐是否存在
        AdminPackage adminPackage = packageService.getById(id);
        if (adminPackage == null) {
            return Result.error(404, "套餐不存在");
        }
        
        boolean success = packageService.updateLevel(id, dto.getLevel());
        return success ? Result.success(true) : Result.error(500, "更新等级失败");
    }

    /**
     * 将实体转换为DTO
     *
     * @param entity 实体
     * @return DTO
     * @author BlackJack
     * @date 2026-01-12
     */
    private AdminPackageDTO convertToDTO(AdminPackage entity) {
        AdminPackageDTO dto = new AdminPackageDTO();
        BeanUtils.copyProperties(entity, dto);

        // 查询并附加权益信息
        List<PackageBenefitDTO> benefits = packageService.getPackageBenefits(entity.getId().longValue());
        dto.setBenefits(benefits);

        // 解析套餐图标URL
        if (entity.getIconDocId() != null) {
            SysDoc doc = sysDocService.getById(entity.getIconDocId());
            dto.setIconUrl(sysDocService.resolveAccessUrl(doc));
        }

        return dto;
    }

    /**
     * 将DTO转换为实体
     *
     * @param dto DTO
     * @return 实体
     * @author BlackJack
     * @date 2026-01-12
     */
    private AdminPackage convertToEntity(AdminPackageDTO dto) {
        AdminPackage entity = new AdminPackage();
        BeanUtils.copyProperties(dto, entity);

        // 道具ID 归一化：留空一律落 NULL（不预设、不自动生成）。
        // 新增走 this.save(entity) → 直接写 NULL；修改时这里先置 null，
        // 让 updateById 跳过该列（忽略 null），随后由 updateMpProductId 显式写值或置 NULL。
        entity.setMpProductId(MpProductIdSupport.trimToNull(dto.getMpProductId()));

        // 将 storageSize 和 unit 转换为 storageBytes
        if (dto.getStorageSize() != null && dto.getUnit() != null) {
            try {
                long size = Long.parseLong(dto.getStorageSize());
                String unit = dto.getUnit().toUpperCase();
                long storageBytes;
                if ("T".equals(unit)) {
                    storageBytes = size * 1024L * 1024L * 1024L * 1024L;
                } else {
                    // 默认 G
                    storageBytes = size * 1024L * 1024L * 1024L;
                }
                entity.setStorageBytes(storageBytes);
            } catch (NumberFormatException e) {
                log.warn("无法解析存储空间大小: {}", dto.getStorageSize());
            }
        }

        return entity;
    }
}