package com.example.ht.controller.admin;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.common.Result;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.dto.AdminSyncItemVO;
import com.example.ht.shop.service.ShopLinkDomainConfigService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.util.*;

@RestController
@RequestMapping("/admin/sync-rules")
@RequiredArgsConstructor
public class AdminSyncItemController {
    private final com.example.ht.syncstats.AutoSyncReadService esReads;

    private final SysDocService sysDocService;
    private final ShopLinkDomainConfigService shopLinkDomainConfigService;

    @GetMapping("/items")
    @Operation(summary = "分页查询自动转存商品同步列表")
    public Result<Map<String, Object>> getItems(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String shopA,
            @RequestParam(required = false) String shopB,
            @RequestParam(required = false) Long ruleId,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String description) {
        Map<String, Object> data = new HashMap<>();
        Map<String,Object> projected = esReads.items(page, size, trim(shopA), trim(shopB), ruleId, status, trim(description));
        Page<AdminSyncItemVO> result = new Page<>();
        result.setRecords((List<AdminSyncItemVO>) projected.get("items"));
        result.setTotal(((Number) projected.get("total")).longValue());
        if (!result.getRecords().isEmpty()) {
            Set<Long> docIds = new HashSet<>();
            for (AdminSyncItemVO item : result.getRecords()) {
                if (item.getMainImageDocId() != null) docIds.add(item.getMainImageDocId());
                if (item.getSourceAvatarDocId() != null) docIds.add(item.getSourceAvatarDocId());
                if (item.getTargetAvatarDocId() != null) docIds.add(item.getTargetAvatarDocId());
            }
            Map<Long, String> urls = docIds.isEmpty() ? Collections.emptyMap()
                    : sysDocService.resolveAccessUrlByIdsIgnoreDeleted(docIds);
            String baseUrl = shopLinkDomainConfigService.getDefaultBaseUrl();
            String prefix = productLinkPrefix(baseUrl);
            for (AdminSyncItemVO item : result.getRecords()) {
                if (StringUtils.hasText(urls.get(item.getMainImageDocId()))) item.setMainImage(urls.get(item.getMainImageDocId()));
                if (StringUtils.hasText(urls.get(item.getSourceAvatarDocId()))) item.setSourceShopAvatarUrl(urls.get(item.getSourceAvatarDocId()));
                if (StringUtils.hasText(urls.get(item.getTargetAvatarDocId()))) item.setTargetShopAvatarUrl(urls.get(item.getTargetAvatarDocId()));
                if (prefix != null && item.getSourceProductId() != null) item.setProductLink(prefix + item.getSourceProductId());
            }
        }
        data.put("items", result.getRecords()); data.put("total", result.getTotal());
        return Result.success(data);
    }

    private String trim(String value) { return StringUtils.hasText(value) ? value.trim() : null; }

    private String productLinkPrefix(String baseUrl) {
        if (!StringUtils.hasText(baseUrl)) return null;
        try {
            URI uri = URI.create(baseUrl.trim());
            if ((!"http".equalsIgnoreCase(uri.getScheme()) && !"https".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null || uri.getRawUserInfo() != null
                    || uri.getRawQuery() != null || uri.getRawFragment() != null) return null;
            return baseUrl.trim().replaceAll("/+$", "") + "/subpages/shop/productDetail/productDetail?id=";
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
