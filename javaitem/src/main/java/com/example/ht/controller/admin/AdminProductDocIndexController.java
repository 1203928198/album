package com.example.ht.controller.admin;

import com.example.ht.common.Result;
import com.example.ht.product.entity.Product;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.service.ProductDocIndexService;
import com.example.ht.security.PermissionService;
import com.example.ht.security.SecurityUserUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "AdminProductDocIndex", description = "管理端商品图片倒排索引维护")
@RestController
@RequestMapping("/admin/product-doc-index")
@RequiredArgsConstructor
public class AdminProductDocIndexController {

    private final ProductDocIndexService productDocIndexService;
    private final ProductMapper productMapper;
    private final PermissionService permissionService;

    @PostMapping("/rebuild-all")
    @Operation(summary = "全量重建商品图片倒排索引")
    public Result<Void> rebuildAll() {
        permissionService.requireAdmin(SecurityUserUtil.currentUserIdOrNull());
        return Result.error(410, "在线全量重建已禁用，请在维护窗口执行离线迁移任务");
    }

    @PostMapping("/rebuild/{productId}")
    @Operation(summary = "重建单个商品的图片倒排索引")
    public Result<Void> rebuildOne(@PathVariable Long productId) {
        permissionService.requireAdmin(SecurityUserUtil.currentUserIdOrNull());
        Product product = productMapper.selectById(productId);
        if (product == null) {
            return Result.error(404, "商品不存在");
        }
        productDocIndexService.rebuildByProduct(product);
        return Result.success(null);
    }
}
