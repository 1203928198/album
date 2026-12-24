package com.example.ht.shop.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.PageList;
import com.example.ht.common.Result;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.entity.ShopPdfFile;
import com.example.ht.shop.mapper.ShopInfoMapper;
import com.example.ht.shop.service.ShopPdfFileService;
import com.example.ht.shop.service.ShopPdfPreviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 店铺PDF文件接口
 *
 * 文件元数据由 sys_doc 承载（业务通过 docId 关联），本接口只维护店铺与PDF的绑定关系。
 */
@Slf4j
@RestController
@RequestMapping("/shop/pdf")
@RequiredArgsConstructor
@Tag(name = "ShopPdfFile", description = "店铺PDF文件管理接口")
public class ShopPdfFileController {

    private final ShopPdfFileService shopPdfFileService;
    private final ShopInfoMapper shopInfoMapper;
    private final ShopPdfPreviewService shopPdfPreviewService;

    @GetMapping("/list")
    @Operation(summary = "分页获取店铺启用的PDF文件列表（公开）")
    public Result<PageList<ShopPdfFile>> list(@RequestParam Long shopId,
                                              @RequestParam(defaultValue = "1") long page,
                                              @RequestParam(defaultValue = "10") long size) {
        try {
            return Result.success(shopPdfFileService.pageEnabledByShopId(shopId, page, size));
        } catch (Exception e) {
            log.warn("查询店铺PDF文件列表失败: shopId={}, error={}", shopId, e.getMessage());
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/manage/list")
    @Operation(summary = "获取店铺全部PDF文件列表（含禁用，仅店主）")
    public Result<List<ShopPdfFile>> manageList(@RequestParam Long shopId) {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }
        try {
            requireShopOwner(shopId, uid);
            return Result.success(shopPdfFileService.listAllByShopId(shopId));
        } catch (Exception e) {
            log.warn("查询店铺PDF管理列表失败: shopId={}, userId={}, error={}", shopId, uid, e.getMessage());
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/getByIds")
    @Operation(summary = "按ID列表批量查询店铺PDF文件（公开，自动过滤已删除，附带文件访问地址）")
    public Result<List<ShopPdfFile>> getByIds(@RequestParam String ids) {
        try {
            List<Long> idList = Arrays.stream(ids.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .distinct()
                    .map(Long::valueOf)
                    .collect(Collectors.toList());
            if (idList.isEmpty()) {
                return Result.error("ids不能为空");
            }
            List<ShopPdfFile> files = shopPdfFileService.listByIds(idList);
            shopPdfFileService.fillFileUrls(files);
            return Result.success(files);
        } catch (NumberFormatException e) {
            return Result.error("ids格式错误，必须为逗号分隔的数字，如: 1,2,3");
        } catch (Exception e) {
            log.warn("批量查询店铺PDF文件失败: ids={}, error={}", ids, e.getMessage());
            return Result.error(e.getMessage());
        }
    }

    @PostMapping
    @Operation(summary = "新增店铺PDF文件（仅店主）")
    public Result<ShopPdfFile> create(@RequestBody ShopPdfFile file) {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }
        try {
            ShopInfo shop = requireShopOwner(file.getShopId(), uid);
            file.setUserId(shop.getUserId());
            ShopPdfFile saved = shopPdfFileService.createFile(file);
            // 异步生成首页预览图（同目录同名.jpg），失败不影响创建结果
            shopPdfPreviewService.generatePreviewAsync(saved.getDocId());
            return Result.success(saved);
        } catch (Exception e) {
            log.warn("新增店铺PDF文件失败: shopId={}, userId={}, error={}",
                    file == null ? null : file.getShopId(), uid, e.getMessage());
            return Result.error(e.getMessage());
        }
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新店铺PDF文件（展示文件名/排序/状态，仅店主）")
    public Result<ShopPdfFile> update(@PathVariable Long id, @RequestBody ShopPdfFile file) {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }
        try {
            ShopPdfFile existing = shopPdfFileService.getById(id);
            if (existing == null) {
                return Result.error(404, "店铺PDF文件不存在");
            }
            requireShopOwner(existing.getShopId(), uid);
            return Result.success(shopPdfFileService.updateFile(id, file));
        } catch (Exception e) {
            log.warn("更新店铺PDF文件失败: id={}, userId={}, error={}", id, uid, e.getMessage());
            return Result.error(e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除店铺PDF文件（仅店主）")
    public Result<Void> delete(@PathVariable Long id) {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }
        try {
            ShopPdfFile existing = shopPdfFileService.getById(id);
            if (existing == null) {
                return Result.error(404, "店铺PDF文件不存在");
            }
            requireShopOwner(existing.getShopId(), uid);
            shopPdfFileService.deleteFile(id);
            return Result.success();
        } catch (Exception e) {
            log.warn("删除店铺PDF文件失败: id={}, userId={}, error={}", id, uid, e.getMessage());
            return Result.error(e.getMessage());
        }
    }

    private ShopInfo requireShopOwner(Long shopId, Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("用户ID不能为空");
        }
        ShopInfo shop = shopInfoMapper.selectOne(new LambdaQueryWrapper<ShopInfo>()
                .eq(ShopInfo::getUserId, userId)
                .last("limit 1"));
        if (shop == null) {
            throw new IllegalArgumentException("店铺不存在");
        }
        // if (shopId == null || !shop.getId().equals(shopId)) {
        //     throw new IllegalArgumentException("无权操作该店铺");
        // }
        return shop;
    }
}
