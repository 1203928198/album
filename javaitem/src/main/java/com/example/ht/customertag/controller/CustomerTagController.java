package com.example.ht.customertag.controller;

import com.example.ht.common.Result;
import com.example.ht.customertag.dto.CustomerTagDTO;
import com.example.ht.customertag.dto.CustomerTagVO;
import com.example.ht.customertag.service.CustomerTagService;
import com.example.ht.security.SecurityUserUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

/**
 * 客户标签控制器
 */
@Slf4j
@RestController
@RequestMapping("/customer/tag")
@RequiredArgsConstructor
@Tag(name = "CustomerTag", description = "客户标签接口")
public class CustomerTagController {
    
    private final CustomerTagService customerTagService;
    
    /**
     * 创建客户标签
     */
    @PostMapping("/create")
    @Operation(summary = "创建客户标签")
    public Result<CustomerTagVO> createTag(@Valid @RequestBody CustomerTagDTO tagDTO) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        
        try {
            CustomerTagVO vo = customerTagService.createTag(userId, tagDTO);
            return Result.success(vo);
        } catch (Exception e) {
            log.error("创建客户标签失败", e);
            return Result.error(500, "创建失败: " + e.getMessage());
        }
    }
    
    /**
     * 更新客户标签
     */
    @PostMapping("/update/{id}")
    @Operation(summary = "更新客户标签")
    public Result<CustomerTagVO> updateTag(@PathVariable Long id, 
                                           @Valid @RequestBody CustomerTagDTO tagDTO) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        
        try {
            CustomerTagVO vo = customerTagService.updateTag(userId, id, tagDTO);
            return Result.success(vo);
        } catch (Exception e) {
            log.error("更新客户标签失败", e);
            return Result.error(500, "更新失败: " + e.getMessage());
        }
    }
    
    /**
     * 删除客户标签
     */
    @PostMapping("/delete/{id}")
    @Operation(summary = "删除客户标签")
    public Result<Boolean> deleteTag(@PathVariable Long id) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        
        try {
            boolean success = customerTagService.deleteTag(userId, id);
            return Result.success(success);
        } catch (Exception e) {
            log.error("删除客户标签失败", e);
            return Result.error(500, "删除失败: " + e.getMessage());
        }
    }
    
    /**
     * 查询我的客户标签列表
     */
    @GetMapping("/list")
    @Operation(summary = "查询我的客户标签列表")
    public Result<List<CustomerTagVO>> listTags() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        
        try {
            List<CustomerTagVO> list = customerTagService.listTagsByUserId(userId);
            return Result.success(list);
        } catch (Exception e) {
            log.error("查询客户标签列表失败", e);
            return Result.error(500, "查询失败: " + e.getMessage());
        }
    }
    
    /**
     * 查询标签详情
     */
    @GetMapping("/detail/{id}")
    @Operation(summary = "查询标签详情")
    public Result<CustomerTagVO> getTagDetail(@PathVariable Long id) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            CustomerTagVO vo = customerTagService.getTagById(userId, id);
            return Result.success(vo);
        } catch (Exception e) {
            log.error("查询标签详情失败", e);
            return Result.error(500, "查询失败: " + e.getMessage());
        }
    }

    /**
     * 获取可选客户列表（我的粉丝）
     */
    @GetMapping("/available-customers")
    @Operation(summary = "获取可选客户列表", description = "返回当前用户的所有粉丝，用于添加到客户标签")
    public Result<?> getAvailableCustomers(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "") String searchWords) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            return customerTagService.getAvailableCustomers(userId, page, size, searchWords);
        } catch (Exception e) {
            log.error("获取可选客户列表失败", e);
            return Result.error(500, "查询失败: " + e.getMessage());
        }
    }

    /**
     * 获取供应商列表（商品「来源」候选项）
     *
     * <p><b>2026-10-29 变更：支持按指定店铺（用户 id）聚合</b></p>
     *
     * <p>原来只按 {@code SecurityUserUtil.currentUserIdOrNull()}（登录用户）聚合，因此列表页
     * 筛选弹窗的「来源」候选永远是"自己的供货商"：店主看自己店没问题，但访客/其它登录用户
     * 在别人店铺里筛选时，等于拿自己商品的供货商 id 去匹配别人商品的 {@code sourceList}，
     * 基本一条都匹配不上（界面有候选、筛出来却是空）。</p>
     *
     * <p>现在新增可选参数 {@code userId}：传入时按该用户（= 被浏览店铺的店主）聚合；
     * 不传时行为与改造前完全一致（仍按登录用户），其它调用方（供货商页等）无需改动。</p>
     *
     * <p>匿名访客走 {@code PublicShopController} 的 {@code GET /public/shop/{shopLink}/suppliers}
     * （{@code /public/**} 在 Spring Security 与 JWT 过滤器中均免鉴权），本接口仍需登录。</p>
     *
     * @param userId      可选：目标店铺主用户 id；为空/非法则取当前登录用户
     * @param page        页码，从 1 开始
     * @param size        每页条数（限制 1~50，避免被当作全量导出接口反复翻页）
     * @param searchWords 昵称/账号关键词
     */
    @GetMapping("/suppliers")
    @Operation(summary = "获取供应商列表", description = "默认返回当前用户商品中的所有供应商（从sourceList中提取）；传 userId 时按该店铺聚合")
    public Result<?> getSuppliers(
            @RequestParam(required = false) Long userId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "") String searchWords) {
        Long currentUserId = SecurityUserUtil.currentUserIdOrNull();
        if (currentUserId == null) {
            return Result.error(401, "未登录");
        }
        // 目标用户：显式指定的店铺优先（>0 才认，避免 userId=0 之类脏参数把结果筛空），
        // 否则回退登录用户 —— 老调用方（未传该参数）行为不变。
        Long targetUserId = (userId != null && userId > 0) ? userId : currentUserId;
        // 分页兜底：page 至少 1，size 限 1~50。
        // 说明：getSuppliers 内部是"先全量聚合再内存分页"，不限上限时大店铺会被当成翻页导出接口。
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 50);
        try {
            return customerTagService.getSuppliers(targetUserId, safePage, safeSize, searchWords);
        } catch (Exception e) {
            log.error("获取供应商列表失败 targetUserId={}", targetUserId, e);
            return Result.error(500, "查询失败: " + e.getMessage());
        }
    }

    /**
     * 获取供应商列表数量
     */
    @GetMapping("/suppliers/count")
    @Operation(summary = "获取供应商列表数量", description = "返回当前用户商品中的所有供应商数量（从sourceList中提取）")
    public Result<Long> getSupplierCount() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            Long count = customerTagService.getSupplierCount(userId);
            return Result.success(count);
        } catch (Exception e) {
            log.error("获取供应商列表数量失败", e);
            return Result.error(500, "查询失败: " + e.getMessage());
        }
    }
}



