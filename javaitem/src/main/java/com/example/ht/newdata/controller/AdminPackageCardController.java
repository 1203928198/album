package com.example.ht.newdata.controller;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.newdata.entity.AdminPackageCard;
import com.example.ht.newdata.entity.AdminPackageCardData;
import com.example.ht.newdata.entity.vo.AdminPackageCardVO;
import com.example.ht.newdata.service.AdminPackageCardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.constraints.NotNull;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/admin/newdata/package-card")
@RequiredArgsConstructor
@Tag(name = "AdminPackageCard", description = "套餐卡密关联管理接口")
@Validated
public class AdminPackageCardController {

    private final AdminPackageCardService packageCardService;

    @GetMapping("/list")
    @Operation(summary = "分页查询套餐卡密关联列表")
    public Result<PageResult<AdminPackageCard>> getPackageCardList(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) Integer status) {
        log.info("查询套餐卡密关联列表，页码：{}，每页数量：{}，状态：{}", page, pageSize, status);
        PageResult<AdminPackageCard> result = packageCardService.getPackageCardList(page, pageSize, status);
        return Result.success(result);
    }

    @GetMapping("/detail/{id}")
    @Operation(summary = "根据ID查询套餐卡密关联详情")
    public Result<AdminPackageCard> getPackageCardDetail(@PathVariable @NotNull Integer id) {
        log.info("查询套餐卡密关联详情，ID：{}", id);
        AdminPackageCard packageCard = packageCardService.getById(id);
        if (packageCard == null) {
            return Result.error(404, "套餐卡密关联不存在");
        }
        return Result.success(packageCard);
    }

    @GetMapping("/by-status/{status}")
    @Operation(summary = "根据状态查询套餐卡密关联列表")
    public Result<List<AdminPackageCard>> getByStatus(@PathVariable @NotNull Integer status) {
        log.info("根据状态查询套餐卡密关联列表，状态：{}", status);
        List<AdminPackageCard> list = packageCardService.getByStatus(status);
        return Result.success(list);
    }

    @PostMapping
    @Operation(summary = "添加套餐卡密关联")
    public Result<Boolean> addPackageCard(@RequestBody AdminPackageCard packageCard) {
        log.info("添加套餐卡密关联，套餐名称：{}", packageCard.getPackageName());
        boolean success = packageCardService.addPackageCard(packageCard);
        return success ? Result.success(true) : Result.error(500, "添加失败，套餐名称可能已存在");
    }

    @PostMapping("/add")
    @Operation(summary = "添加套餐卡密关联")
    public Result<Boolean> addPackageCardData(@RequestBody AdminPackageCardData packageCard) {
        log.info("添加套餐卡密关联，套餐名称：{}", packageCard.getAdminMemberAgentCardList().size());
        boolean success = packageCardService.addPackageCardData(packageCard);
        return success ? Result.success(true) : Result.error(500, "添加失败，套餐名称可能已存在");
    }

    @PostMapping("/save-packages")
    @Operation(summary = "保存套餐数据")
    public Result<Boolean> savePackages(@RequestBody AdminPackageCardData packageCardData) {
//        log.info("保存套餐数据，套餐数量：{}",
//                packageCardData.getAdminPackageList() != null ? packageCardData.getAdminPackageList().size() : 0);

        try {
            boolean success = packageCardService.savePackages(packageCardData);
            return success ? Result.success(true) : Result.error(500, "保存失败");
        } catch (Exception e) {
            log.error("保存套餐数据异常", e);
            return Result.error(500, "保存异常：" + e.getMessage());
        }
    }

    @PutMapping
    @Operation(summary = "更新套餐卡密关联")
    public Result<Boolean> updatePackageCard(@RequestBody AdminPackageCard packageCard) {
        log.info("更新套餐卡密关联，ID：{}", packageCard.getId());
        boolean success = packageCardService.updatePackageCard(packageCard);
        return success ? Result.success(true) : Result.error(500, "更新失败");
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除套餐卡密关联")
    public Result<Boolean> deletePackageCard(@PathVariable @NotNull Integer id) {
        log.info("删除套餐卡密关联，ID：{}", id);
        boolean success = packageCardService.deletePackageCard(id);
        return success ? Result.success(true) : Result.error(500, "删除失败");
    }

    /**
     * 查询套餐卡密关联列表
     *
     * @param page 页码
     * @param pageSize 每页数量
     * @param status 状态
     * @return 套餐卡密关联列表
     */
    @GetMapping("/data-list")
    public Result<PageResult<AdminPackageCardVO>> getPackageCardDataList(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) Integer status) {
        log.info("查询套餐卡密关联列表，页码：{}，每页数量：{}，状态：{}", page, pageSize, status);
        PageResult<AdminPackageCardVO> result = packageCardService.getPackageCardVOList(page, pageSize, status);
        return Result.success(result);
    }
}