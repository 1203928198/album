package com.example.ht.shopstat.controller;

import com.example.ht.common.Result;
import com.example.ht.common.ratelimit.RateLimit;
import com.example.ht.shopstat.dto.ShopStatDTO;
import com.example.ht.shopstat.es.ShopStatViewElasticsearchService;
import com.example.ht.shopstat.service.ShopStatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/shop-stat")
@RequiredArgsConstructor
@Tag(name = "ShopStat", description = "店铺统计接口（ES 预聚合读路径）")
public class ShopStatController {

    private final ShopStatService shopStatService;
    private final ShopStatViewElasticsearchService shopStatViewEsService;

    @GetMapping("/shop/{shopId}")
    @Operation(summary = "按店铺ID读取统计信息（ES 预聚合）")
    @RateLimit(permitsPerSecond = 20.0, burst = 50, key = "shop-stat:shop")
    public Result<ShopStatDTO> byShopId(@PathVariable Long shopId) {
        return Result.success(shopStatService.getByShopId(shopId));
    }

    @GetMapping("/user/{userId}")
    @Operation(summary = "按店主用户ID读取统计信息（ES 预聚合）")
    @RateLimit(permitsPerSecond = 20.0, burst = 50, key = "shop-stat:user")
    public Result<ShopStatDTO> byUserId(@PathVariable Long userId) {
        return Result.success(shopStatService.getByUserId(userId));
    }

    @GetMapping("/link/{shopLink}")
    @Operation(summary = "按店铺链接读取公开统计信息（ES 预聚合）")
    @RateLimit(permitsPerSecond = 20.0, burst = 50, key = "shop-stat:link")
    public Result<ShopStatDTO> byShopLink(@PathVariable String shopLink) {
        return Result.success(shopStatService.getByShopLink(shopLink));
    }

    @GetMapping("/es/user/{userId}")
    @Operation(summary = "首页统计（ES 版）：按店主 userId 单点查询 shop_stat_view 索引",
            description = "返回粉丝数/今日上架/今日动态/商品总数/人气/人气基数；"
                    + "ES 查无/故障/超时一律返回完整默认数据（全 0），不降级 MySQL、无 Redis 兜底")
    @RateLimit(permitsPerSecond = 20.0, burst = 50, key = "shop-stat:es")
    public Result<Map<String, Object>> esByUserId(@PathVariable Long userId) {
        return Result.success(shopStatViewEsService.getUserStat(userId));
    }
}
