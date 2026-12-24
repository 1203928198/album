package com.example.ht.newdata.controller;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.newdata.entity.AdminLevel;
import com.example.ht.newdata.service.AdminLevelService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/admin/level")
@RequiredArgsConstructor
@Tag(name = "AdminLevel", description = "等级规则管理接口")
@Validated
public class AdminLevelController {

    private final AdminLevelService levelService;

    @GetMapping("/list")
    @Operation(summary = "分页查询等级列表")
    public Result<PageResult<AdminLevel>> getLevelList(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        log.info("查询等级列表，页码：{}，每页数量：{}", page, pageSize);
        PageResult<AdminLevel> result = levelService.getLevelList(page, pageSize);
        return Result.success(result);
    }

    @GetMapping("/all")
    @Operation(summary = "获取所有有效等级列表")
    public Result<List<AdminLevel>> getAllActiveLevels() {
        log.info("获取所有有效等级列表");
        List<AdminLevel> levels = levelService.getAllActiveLevels();
        return Result.success(levels);
    }

    @GetMapping("/detail/{id}")
    @Operation(summary = "根据ID查询等级详情")
    public Result<AdminLevel> getLevelDetail(@PathVariable @NotNull Integer id) {
        log.info("查询等级详情，ID：{}", id);
        AdminLevel level = levelService.getById(id);
        if (level == null || level.getDeleted() == 1) {
            return Result.error(404, "等级不存在或已删除");
        }
        return Result.success(level);
    }

    @GetMapping("/by-name/{levelName}")
    @Operation(summary = "根据等级名称查询等级信息")
    public Result<AdminLevel> getLevelByLevelName(@PathVariable @NotNull String levelName) {
        log.info("根据等级名称查询等级信息，等级名称：{}", levelName);
        AdminLevel level = levelService.getLevelByLevelName(levelName);
        if (level == null) {
            return Result.error(404, "未找到相关等级");
        }
        return Result.success(level);
    }

    @GetMapping("/by-sales")
    @Operation(summary = "根据销售额查询对应等级")
    public Result<AdminLevel> getLevelBySalesAmount(@RequestParam @NotNull BigDecimal salesAmount) {
        log.info("根据销售额查询对应等级，销售额：{}", salesAmount);
        AdminLevel level = levelService.getLevelBySalesAmount(salesAmount);
        if (level == null) {
            return Result.error(404, "未找到对应等级");
        }
        return Result.success(level);
    }

    @PostMapping("/add")
    @Operation(summary = "添加等级")
    public Result<Boolean> addLevel(@RequestBody @NotNull AdminLevel level) {
        log.info("添加等级：{}", level);
        boolean result = levelService.addLevel(level);
        if (!result) {
            return Result.error(500, "添加失败，等级名称可能已存在");
        }
        return Result.success(true);
    }

    @PostMapping("/update")
    @Operation(summary = "更新等级")
    public Result<Boolean> updateLevel(@RequestBody @NotNull AdminLevel level) {
        log.info("更新等级：{}", level);
        boolean result = levelService.updateLevel(level);
        if (!result) {
            return Result.error(500, "更新失败，等级不存在或等级名称已存在");
        }
        return Result.success(true);
    }

    @PostMapping("/delete/{id}")
    @Operation(summary = "删除等级")
    public Result<Boolean> deleteLevel(@PathVariable @NotNull Integer id) {
        log.info("删除等级，ID：{}", id);
        boolean result = levelService.removeById(id);
        if (!result) {
            return Result.error(500, "删除失败");
        }
        return Result.success(true);
    }
}