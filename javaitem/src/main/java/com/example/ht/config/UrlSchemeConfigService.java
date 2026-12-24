package com.example.ht.config;

/**
 * URL Scheme 配置服务接口
 * <p>
 * 为 H5 跳转微信小程序的 URL Scheme 提供 appId / appSecret / envVersion 的读取与持久化。
 * 以 Redis（key {@code wx:urlscheme:config}）为主存储，首次未命中时从数据库加载并回写 Redis。
 * </p>
 *
 * @author ht
 * @since 2026-07-14
 */
public interface UrlSchemeConfigService {

    /** 获取环境版本（raw） */
    String getEnvVersion();

    /** 获取 AppId（raw） */
    String getAppId();

    /** 获取 AppSecret（raw） */
    String getAppSecret();

    /** 获取管理端展示用的配置（appSecret 已脱敏） */
    UrlSchemeConfigDTO getConfig();

    /** 全量保存配置到 Redis */
    void saveConfig(UrlSchemeConfigDTO dto);

    /** 重置 envVersion 为 develop，appId/appSecret 保持不变 */
    void resetConfig();
}
