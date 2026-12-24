package com.example.ht.product.controller;

import com.example.ht.common.Result;
import com.example.ht.product.dto.CategoryWithChildrenCountVO;
import com.example.ht.product.dto.ProductCategoryDTO;
import com.example.ht.product.entity.ProductCategory;
import com.example.ht.product.service.ProductCategoryService;
import com.example.ht.util.JwtUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import java.util.List;
import java.util.Map;

/**
 * 商品分类控制器
 *
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@RestController
@RequestMapping("/product/category")
@RequiredArgsConstructor
@Tag(name = "ProductCategory", description = "商品分类接口")
public class ProductCategoryController {

    private final ProductCategoryService categoryService;
    private final JwtUtil jwtUtil;

    @PostMapping("/sort")
    @Operation(summary = "保存大小分类排序")
    public Result<Boolean> sortCategories(
            @Valid @RequestBody com.example.ht.product.dto.CategorySortRequest body,
            HttpServletRequest request) {
        return Result.success(categoryService.reorderCategories(
                getUserIdFromRequest(request), body.getLevel(), body.getCategoryIds()));
    }

    /**
     * 获取分类树形结构
     */
    @GetMapping("/{userId}/tree")
    @Operation(summary = "获取分类树形结构")
    public Result<List<ProductCategory>> getCategoryTree(@PathVariable Long userId) {
        try {
            // 参数验证
            if (userId == null || userId <= 0) {
                return Result.error(400, "用户ID参数错误");
            }
            // 查询用户分类树形结构
            List<ProductCategory> categoryTree = categoryService.getCategoryTree(userId);
            return Result.success(200, "查询成功", categoryTree);
        } catch (Exception e) {
            log.error("查询分类树失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 添加分类
     */
    @PostMapping("/add")
    @Operation(summary = "添加分类")
    public Result<Long> addCategory(@Valid @RequestBody ProductCategoryDTO dto, HttpServletRequest request) {
        try {
            Long userId = getUserIdFromRequest(request);
            Long categoryId = categoryService.addCategory(dto, userId);
            return Result.success(200, "分类添加成功", categoryId);
        } catch (Exception e) {
            log.error("分类添加失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 更新分类
     */
    @PostMapping("/update/{id}")
    @Operation(summary = "更新分类")
    public Result<Boolean> updateCategory(@PathVariable Long id,
                                          @Valid @RequestBody ProductCategoryDTO dto,
                                          HttpServletRequest request) {
        try {
            Long userId = getUserIdFromRequest(request);
            boolean success = categoryService.updateCategory(id, dto, userId);
            return success ? Result.success(200, "分类更新成功", true)
                    : Result.error(400, "分类更新失败");
        } catch (Exception e) {
            log.error("分类更新失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 删除分类
     */
    @PostMapping("/delete/{id}")
    @Operation(summary = "删除分类")
    public Result<Boolean> deleteCategory(@PathVariable Long id, HttpServletRequest request) {
        try {
            Long userId = getUserIdFromRequest(request);
            boolean success = categoryService.deleteCategory(id, userId);
            return success ? Result.success(200, "分类删除成功", true)
                    : Result.error(400, "分类删除失败");
        } catch (Exception e) {
            log.error("分类删除失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 根据ID查询分类详情
     */
    @GetMapping("/detail/{id}")
    @Operation(summary = "根据ID查询分类详情（withProducts=true 时包含关联的商品）")
    public Result<ProductCategory> getCategoryDetailById(@PathVariable Long id,
                                                         @RequestParam(value = "withProducts", defaultValue = "true") boolean withProducts) {
        try {
            ProductCategory category = categoryService.getCategoryDetailById(id, withProducts);
            if (category == null) {
                return Result.error(404, "分类不存在");
            }
            return Result.success(200, "查询成功", category);
        } catch (Exception e) {
            log.error("查询分类详情失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 分页查询分类关联商品
     */
    @GetMapping("/detail/{id}/products")
    @Operation(summary = "分页查询分类关联商品")
    public Result<Map<String, Object>> getCategoryProductsById(@PathVariable Long id,
                                                               @RequestParam(value = "page", defaultValue = "1") Integer page,
                                                               @RequestParam(value = "size", defaultValue = "30") Integer size,
                                                               @RequestParam(value = "keyword", required = false) String keyword) {
        try {
            Map<String, Object> result = categoryService.getCategoryProductsById(id, page, size, keyword);
            return Result.success(200, "查询成功", result);
        } catch (Exception e) {
            log.error("分页查询分类关联商品失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 根据级别查询分类
     * 当查询一级分类时，返回包含二级分类数量的信息
     */
    @GetMapping("/level/{level}")
    @Operation(summary = "根据级别查询分类")
    public Result getCategoriesByLevel(@PathVariable Integer level,
                                       HttpServletRequest request) {
        try {
            // 参数校验：当前分类体系仅支持一级、二级
            if (level == null || level < 1 || level > 2) {
                return Result.error(400, "级别参数错误，level需为1或2");
            }
            Long userId = getUserIdFromRequest(request);

            // 当查询一级分类时，返回包含二级分类数量的信息
            if (level == 1) {
                List<CategoryWithChildrenCountVO> categories = categoryService.getLevel1CategoriesWithChildrenCount(userId);
                return Result.success(200, "查询成功", categories);
            } else {
                List<ProductCategory> categories = categoryService.getCategoriesByLevel(userId, level);
                return Result.success(200, "查询成功", categories);
            }
        } catch (Exception e) {
            log.error("查询分类失败", e);
            return Result.error(400, e.getMessage());
        }
    }
    /**
     * 分页获取可关联的二级分类（用于一级分类关联）。
     *
     * <p>小分类可挂多个一级分类，因此返回该用户的二级分类候选；
     * 已关联在当前一级分类下的项由前端按 disabledIds 置灰。</p>
     */
    @GetMapping("/unlinked-secondary")
    @Operation(summary = "分页获取可关联的二级分类（含已关联其它一级分类的项）")
    public Result<Map<String, Object>> getUnlinkedSecondaryCategories(
            HttpServletRequest request,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "offset", defaultValue = "0") Integer offset,
            @RequestParam(value = "limit", defaultValue = "100") Integer limit) {
        try {
            Long userId = getUserIdFromRequest(request);
            Map<String, Object> result = categoryService.getAvailableSecondaryCategories(userId, keyword, offset, limit);
            return Result.success(200, "查询成功", result);
        } catch (Exception e) {
            log.error("查询未关联二级分类失败", e);
            return Result.error(400, e.getMessage());
        }
    }
    /**
     * 根据ID查询分类
     */
//    @GetMapping("/{id}")
//    @Operation(summary = "根据ID查询分类")
//    public Result<ProductCategory> getCategoryById(@PathVariable Long id) {
//        try {
//            ProductCategory category = categoryService.getCategoryById(id);
//            if (category == null) {
//                return Result.error(404, "分类不存在");
//            }
//            return Result.success(200, "查询成功", category);
//        } catch (Exception e) {
//            log.error("查询分类失败", e);
//            return Result.error(400, e.getMessage());
//        }
//    }
    /**
     * 查询所有二级分类
     */
    @GetMapping("/level2")
    @Operation(summary = "查询所有二级分类")
    public Result<List<ProductCategory>> getLevel2Categories(HttpServletRequest request) {
        try {
            Long userId = getUserIdFromRequest(request);
            List<ProductCategory> categories = categoryService.getLevel2Categories(userId);
            return Result.success(200, "查询成功", categories);
        } catch (Exception e) {
            log.error("查询二级分类失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 查询用户的所有分类
     */
    @GetMapping("/my")
    @Operation(summary = "查询当前用户的分类列表")
    public Result<List<ProductCategory>> getMyCategories(HttpServletRequest request) {
        try {
            Long userId = getUserIdFromRequest(request);
            List<ProductCategory> categoryTree = categoryService.getCategoryTree(userId);
            return Result.success(200, "查询成功", categoryTree);
        } catch (Exception e) {
            log.error("查询用户分类失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 查询子分类
     */
    @GetMapping("/sub/{parentId}")
    @Operation(summary = "查询子分类")
    public Result<List<ProductCategory>> getSubCategories(@PathVariable Long parentId,
                                                          HttpServletRequest request) {
        try {
            Long userId = getUserIdFromRequest(request);
            List<ProductCategory> categories = categoryService.getSubCategories(parentId, userId);
            return Result.success(200, "查询成功", categories);
        } catch (Exception e) {
            log.error("查询子分类失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 查询指定用户的子分类（公开，按路径用户ID查询，用于浏览他人店铺分类）
     */
    @GetMapping("/{userId}/sub/{parentId}")
    @Operation(summary = "查询指定用户的子分类")
    public Result<List<ProductCategory>> getSubCategoriesByUser(@PathVariable Long userId,
                                                                @PathVariable Long parentId) {
        try {
            if (userId == null || userId <= 0) {
                return Result.error(400, "用户ID参数错误");
            }
            List<ProductCategory> categories = categoryService.getSubCategories(parentId, userId);
            return Result.success(200, "查询成功", categories);
        } catch (Exception e) {
            log.error("查询指定用户子分类失败", e);
            return Result.error(400, e.getMessage());
        }
    }


    /**
     * 按ID列表批量查询分类（公开，不限制用户ID）
     */
    @PostMapping("/batch-ids")
    @Operation(summary = "按ID列表批量查询分类（不限制用户ID）")
    public Result<List<ProductCategory>> getCategoriesByIds(@RequestBody List<Long> ids) {
        try {
            if (ids == null || ids.isEmpty()) {
                return Result.error(400, "ID列表不能为空");
            }
            List<ProductCategory> categories = categoryService.getCategoriesByIds(ids);
            return Result.success(200, "查询成功", categories);
        } catch (Exception e) {
            log.error("批量查询分类失败", e);
            return Result.error(400, e.getMessage());
        }
    }


    /**
     * 从请求中获取用户ID
     */
    private Long getUserIdFromRequest(HttpServletRequest request) {
        String token = extractToken(request);
        if (token == null) {
            throw new RuntimeException("未登录");
        }
        return Long.valueOf(jwtUtil.getUserIdFromToken(token));
    }

    /**
     * 从请求头中提取token
     */
    private String extractToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        return null;
    }
}
