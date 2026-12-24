package com.example.ht.config;

import cn.hutool.core.util.StrUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 启动时自检：打印「各端微信登录实际用的是哪套 appid」，并在两套小程序凭证不一致时告警。
 *
 * <p><b>为什么要这个自检：</b></p>
 * 当前微信小程序相关凭证在仓库里存在<b>三套互不覆盖</b>的配置来源：
 * <ol>
 *   <li><b>小程序登录</b>（POST /user/auth/wxLogin → jscode2session）：
 *       yml 的 {@code wx.appid} / {@code wx.app-secret}
 *       （见 {@code WxAuthServiceImpl#getWxSessionInfo}）；</li>
 *   <li><b>小程序码 / URL Scheme / H5 跳小程序登录</b>（GET /wx/urlScheme、生成小程序码）：
 *       数据库 {@code system_config} 的 {@code wechat_pay_config_appid} +
 *       {@code miniapp_app_secret}，运行期缓存在 Redis {@code wx:urlscheme:config}
 *       （见 {@code UrlSchemeConfigServiceImpl} / {@code WeChatServiceImpl#getUrlSchemeAccessToken}）；</li>
 *   <li><b>H5 / PC 网站应用扫码登录</b>（GET /wx/authorize）：
 *       {@code wx.open.app-id} / {@code wx.open.app-secret}。</li>
 * </ol>
 * <p>三套凭证只要任意一套的 appid 与 appsecret 不配对，微信就返回
 * {@code 40125 invalid appsecret}（见 {@code WxAuthServiceImpl#describeMiniAppAuthError}）。
 * 历史上就出现过「H5 扫码能出二维码，但点微信登录报 invalid appsecret」的排查困难场景——
 * 原因是两个入口用了不同来源的凭证。启动时把这三套 appid 打印出来（<b>只打 appid，绝不打 secret</b>），
 * 并对「小程序登录 appid ≠ H5 跳小程序 appid」直接 WARN，能让配置漂移在重启日志里一眼可见。</p>
 *
 * <p><b>不做的事：</b>不做任何自动纠正、不联网校验、不读写数据库配置，
 * 只打日志，避免把配置问题隐藏掉。</p>
 *
 * @author ht
 * @since 2026-09-25
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WxCredentialSelfCheck implements ApplicationRunner {

    /** 小程序登录凭证（yml: wx.appid / wx.app-secret） */
    private final WxConfig wxConfig;

    /** H5 跳小程序 / 小程序码凭证（DB system_config → Redis wx:urlscheme:config） */
    private final UrlSchemeConfigService urlSchemeConfigService;

    /** 当前生效的 Spring profile，便于甲方确认线上到底加载了哪份 yml */
    @Value("${spring.profiles.active:default}")
    private String activeProfile;

    @Override
    public void run(ApplicationArguments args) {
        String loginAppId = wxConfig.getAppid();
        boolean loginSecretBlank = StrUtil.isBlank(wxConfig.getAppSecret());

        String schemeAppId = null;
        boolean schemeSecretBlank = true;
        try {
            schemeAppId = urlSchemeConfigService.getAppId();
            schemeSecretBlank = StrUtil.isBlank(urlSchemeConfigService.getAppSecret());
        } catch (Exception e) {
            log.warn("[微信凭证自检] 读取 URL Scheme 配置失败（Redis/DB 不可用？）: {}", e.getMessage());
        }

        log.info("[微信凭证自检] 生效 profile={}", activeProfile);
        log.info("[微信凭证自检] 小程序登录(jscode2session) 使用 wx.appid={}, wx.app-secret 是否为空={}",
                loginAppId, loginSecretBlank);
        log.info("[微信凭证自检] H5 跳小程序/小程序码 使用 wechat_pay_config_appid={}, miniapp_app_secret 是否为空={}",
                schemeAppId, schemeSecretBlank);

        if (loginSecretBlank) {
            log.warn("[微信凭证自检] wx.app-secret 为空 → 小程序登录必然失败(invalid appsecret)。"
                    + "请在部署环境变量 WX_APP_SECRET 或对应 profile 的 application-*.yml 中补齐。");
        }
        if (schemeAppId != null && loginAppId != null && !schemeAppId.equals(loginAppId)) {
            log.warn("[微信凭证自检] 小程序登录 appid({}) 与 H5 跳小程序 appid({}) 不一致！"
                            + "两套凭证分别来自 wx.appid 与 system_config.wechat_pay_config_appid，"
                            + "请确认是否其中一套写混/过期（H5 能出二维码不代表小程序登录能通，反之亦然）。",
                    loginAppId, schemeAppId);
        }
    }
}
