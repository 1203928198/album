package com.example.ht.producttag.controller;

import com.example.ht.common.Result;
import com.example.ht.producttag.dto.ProductAttrTagCreateDTO;
import com.example.ht.producttag.dto.ProductAttrTagUpdateDTO;
import com.example.ht.producttag.service.ProductAttrTagService;
import com.example.ht.producttag.vo.ProductAttrTagVO;
import com.example.ht.security.SecurityUserUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/product/attr-tags")
@RequiredArgsConstructor
@Tag(name = "ProductAttrTag", description = "商品规格/颜色标签库")
public class ProductAttrTagController {
    private final ProductAttrTagService productAttrTagService;

    @GetMapping
    @Operation(summary = "查询规格/颜色标签库（系统+我的）")
    public Result<List<ProductAttrTagVO>> list(@RequestParam String type,
                                              @RequestParam(required = false, defaultValue = "ALL") String scope) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        try {
            return Result.success(productAttrTagService.listForUser(userId, type, scope));
        } catch (Exception e) {
            log.error("查询标签库失败", e);
            return Result.error(500, "查询失败: " + e.getMessage());
        }
    }

    @PostMapping
    @Operation(summary = "新增自定义标签")
    public Result<ProductAttrTagVO> create(@Valid @RequestBody ProductAttrTagCreateDTO dto) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        try {
            return Result.success(productAttrTagService.createForUser(userId, dto));
        } catch (Exception e) {
            log.error("新增标签失败", e);
            return Result.error(500, "新增失败: " + e.getMessage());
        }
    }

    @PutMapping("/{id}")
    @Operation(summary = "修改自定义标签")
    public Result<ProductAttrTagVO> update(@PathVariable Long id, @Valid @RequestBody ProductAttrTagUpdateDTO dto) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        try {
            return Result.success(productAttrTagService.updateForUser(userId, id, dto));
        } catch (Exception e) {
            log.error("修改标签失败", e);
            return Result.error(500, "修改失败: " + e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除自定义标签")
    public Result<Boolean> delete(@PathVariable Long id) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        try {
            return Result.success(productAttrTagService.deleteForUser(userId, id));
        } catch (Exception e) {
            log.error("删除标签失败", e);
            return Result.error(500, "删除失败: " + e.getMessage());
        }
    }
}
