package com.example.ht.shop.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.ht.common.Result;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.shop.cache.ShopHomeSwrCacheService;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.mapper.ShopInfoMapper;
import com.example.ht.shop.service.ShopLinkButtonLoginConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.Map;

/**
 * 相册网址（链接店铺）访客按钮「登录模式」的小程序端开关（需求11.1-26 后补，
 * 需求 8 调整为按每个店铺独立配置）。
 *
 * <p>本控制器只读写<b>当前登录店主自己的 shop_info 行</b>：
 * {@code button_login_mode = NULL} 表示跟随平台默认，1/2 表示店铺覆盖。
 * 管理端 system_config 继续作为平台默认值，不在这里改写；不同店铺之间互不影响。</p>
 *
 * <p>开关取值（与前端 subpages/mine/shopLink/shopLink.vue 的「关 / 1 / 2」一一对应）：</p>
 * <ul>
 *   <li>{@value #SWITCH_OFF}（跟随平台默认）：把 shop_info 列清为 NULL；</li>
 *   <li>{@value #SWITCH_LOGIN_REQUIRED}（1）：点击需要登录（弹登录引导）；</li>
 *   <li>{@value #SWITCH_JUMP_MINI_PROGRAM}（2）：跳转小程序对应界面。</li>
 * </ul>
 *
 * <p>权限：{@code /shop/**} 在 SimpleSecurityConfig 里是 permitAll，所以这里和其它店主接口
 * 一样用 {@link SecurityUserUtil#currentUserIdOrNull()} 显式校验登录，未登录返回 401，
 * 避免匿名调用者改写店铺配置。保存成功后主动失效该店铺的 SWR 缓存，保证访客立即读到新模式。</p>
 */
@Slf4j
@Tag(name = "ShopLinkButtonLoginSetting", description = "链接店铺访客按钮登录模式（小程序端开关）")
@RestController
@RequestMapping("/shop/link-button-login")
@RequiredArgsConstructor
public class ShopLinkButtonLoginSettingController {

    /** 跟随平台默认：保存时把 shop_info.button_login_mode 清为 NULL。 */
    public static final int SWITCH_OFF = 0;
    /** 模式1：点击需要登录（弹登录）。 */
    public static final int SWITCH_LOGIN_REQUIRED = ShopLinkButtonLoginConfigService.MODE_LOGIN_REQUIRED;
    /** 模式2：跳转对应小程序界面。 */
    public static final int SWITCH_JUMP_MINI_PROGRAM = ShopLinkButtonLoginConfigService.MODE_JUMP_MINI_PROGRAM;

    private final ShopInfoMapper shopInfoMapper;
    private final ShopLinkButtonLoginConfigService configService;
    private final ShopHomeSwrCacheService shopHomeSwrCacheService;

    @GetMapping("/setting")
    @Operation(summary = "读取链接店铺访客按钮登录模式（小程序端开关）")
    public Result<Map<String, Object>> getSetting() {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }
        ShopInfo shop = findCurrentShop(uid);
        if (shop == null) {
            return Result.error(404, "请先开通店铺");
        }
        int storedMode = normalizeStoredMode(shop.getButtonLoginMode());
        return Result.success(buildResult(storedMode, configService.getConfig(shop)));
    }

    @PostMapping("/setting")
    @Operation(summary = "保存链接店铺访客按钮登录模式（小程序端开关）")
    public Result<Map<String, Object>> saveSetting(@RequestBody(required = false) Map<String, Object> body) {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }
        ShopInfo shop = findCurrentShop(uid);
        if (shop == null) {
            return Result.error(404, "请先开通店铺");
        }
        Object rawMode = body == null ? null : body.get("mode");
        Integer mode = parseSwitchValue(rawMode);
        if (mode == null) {
            return Result.error(400, "模式取值必须是 0（跟随平台默认）/ 1（需要登录）/ 2（跳转小程序）");
        }
        try {
            // 只更新当前店铺的这一列：0 写 NULL，1/2 写实际模式。
            // 使用 UpdateWrapper 的显式 set，确保 NULL 能真正落库（实体 updateStrategy 对 updateById 有效，
            // 但这里只允许改一个字段，避免把店铺其它列一并覆盖）。
            LambdaUpdateWrapper<ShopInfo> update = new LambdaUpdateWrapper<ShopInfo>()
                    .eq(ShopInfo::getId, shop.getId())
                    .set(ShopInfo::getButtonLoginMode, mode == SWITCH_OFF ? null : mode);
            int updated = shopInfoMapper.update(null, update);
            if (updated <= 0) {
                return Result.error(500, "保存失败，请稍后重试");
            }
            evictShopHomeCache(shop, uid);
            // 重新按店铺读取，确保“跟随平台默认”时返回的是平台当前真实模式，而不是旧值。
            ShopLinkButtonLoginConfigService.ShopLinkButtonLoginConfig effective =
                    configService.getConfig(shop.getId());
            log.info("店铺级访客按钮登录模式已更新: userId={}, shopId={}, mode={}, effectiveMode={}",
                    uid, shop.getId(), mode, effective.getButtonLoginMode());
            return Result.success(buildResult(mode, effective));
        } catch (Exception e) {
            log.error("保存店铺级访客按钮登录模式失败: userId={}, shopId={}, mode={}",
                    uid, shop.getId(), mode, e);
            return Result.error(500, "保存失败，请稍后重试");
        }
    }

    /**
     * 查询当前登录店主自己的店铺行。
     *
     * <p>只 select 开关需要的四列，避免把域名证书等大字段读出来。shop_info.user_id 唯一，
     * 正常最多一行；last("limit 1") 是历史脏数据的兜底。</p>
     */
    private ShopInfo findCurrentShop(Long uid) {
        return shopInfoMapper.selectOne(new LambdaQueryWrapper<ShopInfo>()
                .select(ShopInfo::getId, ShopInfo::getUserId, ShopInfo::getShopLink, ShopInfo::getButtonLoginMode)
                .eq(ShopInfo::getUserId, uid)
                .last("limit 1"));
    }

    /** 数据库存量模式归一到开关档位：只有 1/2 是店铺覆盖，其它（含 NULL/0）显示为跟随平台默认。 */
    private int normalizeStoredMode(Integer storedMode) {
        if (storedMode != null
                && (storedMode == SWITCH_LOGIN_REQUIRED || storedMode == SWITCH_JUMP_MINI_PROGRAM)) {
            return storedMode;
        }
        return SWITCH_OFF;
    }

    /** 0/1/2（含字符串形态）合法，其它返回 null。 */
    private Integer parseSwitchValue(Object raw) {
        if (raw == null) {
            return null;
        }
        String text = String.valueOf(raw).trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            int value = Integer.parseInt(text);
            if (value == SWITCH_OFF || value == SWITCH_LOGIN_REQUIRED || value == SWITCH_JUMP_MINI_PROGRAM) {
                return value;
            }
            return null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 保存后立即失效该店铺的公开主页缓存。
     *
     * <p>公开页 key 是 public:{link}；店主/匿名视角的 home:{link}:{userId} 也一并清掉，
     * 避免店主返回店铺页时仍看到旧模式。其它访客视角的 key 由 SWR 30 秒内自动重建。</p>
     */
    private void evictShopHomeCache(ShopInfo shop, Long uid) {
        if (shop == null || !StringUtils.hasText(shop.getShopLink())) {
            return;
        }
        String link = shop.getShopLink().trim().toLowerCase();
        if (uid == null) {
            shopHomeSwrCacheService.evict("public:" + link, "home:" + link + ":null");
            return;
        }
        shopHomeSwrCacheService.evict(
                "public:" + link,
                "home:" + link + ":null",
                "home:" + link + ":" + uid);
    }

    /**
     * 统一返回体。
     *
     * @param mode 店铺自己的开关档位（0=跟随平台默认，1/2=店铺覆盖）
     * @param effective 合并平台默认后的实际生效配置
     */
    private Map<String, Object> buildResult(int mode,
                                            ShopLinkButtonLoginConfigService.ShopLinkButtonLoginConfig effective) {
        Map<String, Object> data = new HashMap<>(8);
        data.put("mode", mode);
        data.put("buttonLoginMode", effective.getButtonLoginMode());
        data.put("effectiveModeText", effective.isJumpToMiniProgramMode()
                ? "跳转对应小程序界面" : "点击需要登录");
        data.put("source", mode == SWITCH_OFF ? "platform_default" : "shop");
        if (mode == SWITCH_OFF) {
            data.put("modeText", "跟随平台默认（当前：" + data.get("effectiveModeText") + "）");
        } else if (mode == SWITCH_JUMP_MINI_PROGRAM) {
            data.put("modeText", "跳转对应小程序界面");
        } else {
            data.put("modeText", "点击需要登录");
        }
        return data;
    }
}
