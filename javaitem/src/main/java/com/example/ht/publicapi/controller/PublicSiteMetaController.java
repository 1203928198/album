package com.example.ht.publicapi.controller;

import com.example.ht.common.Result;
import com.example.ht.newdata.dto.SiteMetaConfigVO;
import com.example.ht.newdata.service.SystemConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台总站站点信息（匿名可读）。
 *
 * <p>背景（需求「Web平台总站配置（聚合平台，和独立外链店铺配置隔离，互不干扰）」）：
 * 管理端「系统设置 → 官网配置」早就能配浏览器标题/图标/keywords/description 并落
 * {@code system_config}，但一直没有读取方 —— H5 首页标题写死在构建产物里，
 * meta 与 favicon 完全缺失。本接口把这份配置以**只读、脱敏**的方式暴露给 H5 总站。</p>
 *
 * <p>为什么放在 {@code /public/**} 下：</p>
 * <ul>
 *   <li>总站 H5 有大量**匿名访客**（未登录用户先浏览），{@code /admin/system-config/**}
 *       需要管理员 token，H5 根本拿不到；</li>
 *   <li>{@code /public/**} 已在 {@code SimpleSecurityConfig} 与
 *       {@code JwtAuthenticationFilter#shouldSkipAuthentication} 双重放行，
 *       且 C 端 {@code utils/http.js} 的 {@code isPublicRequestUrl} 也认 {@code /public/}，
 *       匿名请求不会被前置登录拦截带走。</li>
 * </ul>
 *
 * <p>安全边界：只返回 4 个展示类字段，不含任何密钥、支付、数据库配置。</p>
 */
@Slf4j
@Tag(name = "PublicSiteMeta", description = "平台总站站点信息（H5 匿名读取）")
@RestController
@RequestMapping("/public/site-meta")
@RequiredArgsConstructor
public class PublicSiteMetaController {

    private final SystemConfigService systemConfigService;

    /**
     * 获取平台总站站点信息。
     *
     * @return 浏览器标题/图标/keywords/description；未配置的项返回空串
     */
    @GetMapping
    @Operation(summary = "获取平台总站站点信息",
            description = "浏览器标题、图标、keywords、description；仅供平台总站（my-shop H5）使用，"
                    + "外链店铺仍读各自店铺配置；无需登录")
    public Result<SiteMetaConfigVO> getSiteMetaConfig() {
        try {
            return Result.success(systemConfigService.getSiteMetaConfig());
        } catch (Exception e) {
            // 站点信息属于增强项：取不到时让前端保持原有标题/图标即可，不能影响页面加载
            log.error("获取平台总站站点信息失败", e);
            return Result.error(500, "获取站点配置失败");
        }
    }
}
