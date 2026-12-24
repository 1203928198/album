package com.example.ht.shop.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.Result;
import com.example.ht.shop.entity.ShopDomainOperationLog;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.entity.ShopLinkDomainConfig;
import com.example.ht.shop.mapper.ShopInfoMapper;
import com.example.ht.shop.service.CustomDomainAuditService;
import com.example.ht.shop.service.ShopDomainOperationLogQueryService;
import com.example.ht.shop.service.ShopLinkDomainConfigService;
import com.example.ht.shop.service.ShopDomainDeployTaskService;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.user.util.UserAvatarResolver;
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
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/admin/shop-link-domains")
@RequiredArgsConstructor
public class AdminShopLinkDomainConfigController {

    private final ShopLinkDomainConfigService configService;
    private final ShopInfoMapper shopInfoMapper;
    private final CustomDomainAuditService customDomainAuditService;
    private final ShopDomainDeployTaskService deployTaskService;
    private final ShopDomainOperationLogQueryService operationLogQueryService;
    private final UserMapper userMapper;
    private final UserAvatarResolver userAvatarResolver;

    @GetMapping
    public Result<List<ShopLinkDomainConfig>> list() {
        return Result.success(configService.listAll());
    }

    @PostMapping
    public Result<ShopLinkDomainConfig> create(@RequestBody ShopLinkDomainConfig config) {
        try {
            return Result.success(configService.createConfig(config));
        } catch (Exception e) {
            log.warn("新增店铺链接主域名配置失败", e);
            return Result.error(e.getMessage());
        }
    }

    @PutMapping("/{id}")
    public Result<ShopLinkDomainConfig> update(@PathVariable Long id,
                                               @RequestBody ShopLinkDomainConfig config) {
        try {
            return Result.success(configService.updateConfig(id, config));
        } catch (Exception e) {
            log.warn("更新店铺链接主域名配置失败: id={}", id, e);
            return Result.error(e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        try {
            configService.deleteConfig(id);
            return Result.success();
        } catch (Exception e) {
            log.warn("删除店铺链接主域名配置失败: id={}", id, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 域名绑定列表（管理端「域名审核」Tab / 「用户自有域名申请」表格同源）。
     *
     * <p>甲方第 10 条「域名绑定列表显示用户头像」：返回值仍是 ShopInfo 实体（字段语义、排序不变），
     * 只是额外回填两个<b>非数据库</b>展示字段 {@code userAvatar} / {@code userNickname}
     * （ShopInfo 上 @TableField(exist=false)）。头像复用既有工具
     * {@link UserAvatarResolver}（头像文档URL &gt; avatar_url &gt; avatar_name），
     * 不新造解析器、不给表加列。</p>
     *
     * <p>健壮性：用户查询/头像解析失败只记 warn，列表照常返回（头像留空）。</p>
     */
    @GetMapping("/submissions")
    public Result<List<ShopInfo>> submissions() {
        List<ShopInfo> rows = shopInfoMapper.selectList(new LambdaQueryWrapper<ShopInfo>()
                .isNotNull(ShopInfo::getCustomDomain)
                .ne(ShopInfo::getCustomDomain, "")
                .orderByDesc(ShopInfo::getUpdateTime));
        enrichUserDisplayFields(rows);
        return Result.success(rows);
    }

    /** 批量补齐店主头像/昵称（失败只 warn，不影响列表返回） */
    private void enrichUserDisplayFields(List<ShopInfo> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        try {
            Set<Long> userIds = rows.stream()
                    .filter(Objects::nonNull)
                    .map(ShopInfo::getUserId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            if (userIds.isEmpty()) {
                return;
            }
            List<User> users = userMapper.selectBatchIds(userIds);
            if (users == null || users.isEmpty()) {
                return;
            }
            Map<Long, String> avatarUrls = userAvatarResolver.resolveByUserId(users);
            Map<Long, User> byId = new HashMap<>();
            for (User user : users) {
                if (user != null && user.getId() != null) {
                    byId.put(user.getId(), user);
                }
            }
            for (ShopInfo row : rows) {
                if (row == null || row.getUserId() == null) {
                    continue;
                }
                row.setUserAvatar(avatarUrls == null ? null : avatarUrls.get(row.getUserId()));
                User user = byId.get(row.getUserId());
                if (user == null) {
                    continue;
                }
                if (StringUtils.hasText(user.getNickname())) {
                    row.setUserNickname(user.getNickname().trim());
                } else if (StringUtils.hasText(user.getUsername())) {
                    // 没设昵称时回退用户名，避免这一列整片空白（与「操作历史」列表口径一致）
                    row.setUserNickname(user.getUsername().trim());
                }
            }
        } catch (Exception e) {
            log.warn("域名绑定列表：组装店主头像/昵称失败，头像列留空: error={}", e.getMessage());
        }
    }

    @PostMapping("/submissions/{shopId}/auto-audit")
    public Result<ShopInfo> autoAudit(@PathVariable Long shopId) {
        try {
            ShopInfo shop = shopInfoMapper.selectById(shopId);
            return Result.success(customDomainAuditService.auditAndSave(shop));
        } catch (Exception e) {
            log.warn("自动审核自有域名失败: shopId={}", shopId, e);
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/submissions/{shopId}/review")
    public Result<ShopInfo> review(@PathVariable Long shopId, @RequestBody Map<String, Object> body) {
        try {
            boolean approved = Boolean.TRUE.equals(body.get("approved"));
            String reason = body.get("reason") == null ? null : String.valueOf(body.get("reason"));
            if (!approved && !StringUtils.hasText(reason)) {
                return Result.error("驳回时必须填写原因");
            }
            return Result.success(customDomainAuditService.review(shopId, approved, reason));
        } catch (Exception e) {
            log.warn("手动审核自有域名失败: shopId={}", shopId, e);
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/submissions/{shopId}/deploy")
    public Result<ShopInfo> deploy(@PathVariable Long shopId) {
        try {
            ShopInfo shop = shopInfoMapper.selectById(shopId);
            if (shop == null || !CustomDomainAuditService.APPROVED.equals(shop.getCustomDomainAuditStatus())) {
                return Result.error("域名尚未审核通过");
            }
            deployTaskService.enqueueDeploy(shop);
            return Result.success(shopInfoMapper.selectById(shopId));
        } catch (Exception e) {
            log.warn("重新部署自有域名失败: shopId={}", shopId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 自定义域名操作历史（需求11.1-10：解绑域名历史记录），可按用户/店铺/动作筛选。
     *
     * <p>需求「历史列表用户昵称 头像显示出来」「历史记录显示管理员审核状态 部署状态」：
     * 每条记录追加 userNickname / userAvatar / auditStatus / auditStatusText / auditReason /
     * deployStatus / deployStatusText，老字段与筛选、排序、上限行为完全不变。
     * 组装逻辑见 {@link ShopDomainOperationLogQueryService}（关联查询，不给日志表加列）。</p>
     */
    @GetMapping("/operation-log")
    public Result<List<ShopDomainOperationLog>> operationLog(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long shopId,
            @RequestParam(required = false) String action) {
        return Result.success(operationLogQueryService.list(userId, shopId, action));
    }
}
