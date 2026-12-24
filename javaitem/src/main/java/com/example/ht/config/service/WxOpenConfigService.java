package com.example.ht.config.service;

import com.example.ht.config.WxOpenConfigDTO;
import com.example.ht.config.WxOpenConfigVO;

/**
 * 微信开放平台配置服务
 * <p>
 * 提供从 Redis 读写微信开放平台配置的能力，支持 YAML 兜底。
 * </p>
 *
 * @author ht
 * @since 2026-06-03
 */
public interface WxOpenConfigService {

    /**
     * 获取微信开放平台配置（含来源信息）
     * <p>
     * 优先从 Redis 读取；若 Redis 中不存在，直接返回 YAML 兜底配置，不写回 Redis。
     * 只有管理员通过管理后台显式保存或重置配置时才会更新 Redis。
     * </p>
     *
     * @return 微信开放平台配置 VO（包含 config、source、cacheRemainingSeconds）
     */
    WxOpenConfigVO getConfig();

    /**
     * 更新微信开放平台配置（全量覆盖）
     *
     * @param dto 新的配置信息
     */
    void saveConfig(WxOpenConfigDTO dto);

    /**
     * 重置配置：从 YAML 兜底配置重新加载并写入 Redis
     * <p>
     * 仅在管理员显式点击"重置配置"时调用。
     * </p>
     */
    void resetConfig();

    /**
     * 清除 Redis 缓存配置
     * <p>
     * 仅删除 Redis key，不写回。一般应使用 {@link #resetConfig()} 来重置为默认配置。
     * </p>
     */
    void deleteConfig();
}
