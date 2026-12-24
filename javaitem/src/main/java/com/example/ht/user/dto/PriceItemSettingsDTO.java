package com.example.ht.user.dto;

import lombok.Data;

import java.util.ArrayList;

/**
 * 价格管理（店铺级）配置：5 个价格项的启用状态与默认可见性，发布商品时复用
 */
@Data
public class PriceItemSettingsDTO {

    /**
     * 配置格式版本。
     * v1（历史）：拿货价 1=私密 2=隐藏，其余 4 项 1-4 对应「谁能看」四档、5=隐藏
     * v2（当前）：5 个价格项统一为 1=公开 2=私密 3=部分可见 4=不给谁看，是否展示由 enabled 开关决定
     * 缺失即视为 v1，读取时在内存里换算，不回写数据库
     */
    public static final int SCHEMA_VERSION = 2;

    /**
     * 售价：固定启用，仅配置默认可见性
     */
    private PriceItemSettingDTO price;

    /**
     * 拿货价
     */
    private PriceItemSettingDTO take;

    /**
     * 批发价
     */
    private PriceItemSettingDTO wholesale;

    /**
     * 打包价
     */
    private PriceItemSettingDTO myPackage;

    /**
     * 代发价
     */
    private PriceItemSettingDTO offer;

    /**
     * 配置格式版本，见 {@link #SCHEMA_VERSION}
     */
    private Integer schemaVersion;

    /**
     * 未配置时的默认值：售价公开，其余 4 项默认私密
     * 5 个价格项在商品编辑页固定展示（与商品发布页一致），enabled 恒为 true
     * 可见性与「谁能看」页面保持一致：1=公开 2=私密 3=部分可见 4=不给谁看
     */
    public static PriceItemSettingsDTO defaults() {
        PriceItemSettingsDTO settings = new PriceItemSettingsDTO();
        settings.setSchemaVersion(SCHEMA_VERSION);
        settings.setPrice(buildItem(true, 1));
        settings.setTake(buildItem(true, 2));
        settings.setWholesale(buildItem(true, 2));
        settings.setMyPackage(buildItem(true, 2));
        settings.setOffer(buildItem(true, 2));
        return settings;
    }

    /**
     * 兼容历史配置（v1 → v2），仅在内存中换算，不写库。
     * v1 里拿货价的 1/2 分别是「私密/隐藏」，v2 统一为四档，旧值一律落到「私密」；
     * 其余价格项的 5（旧隐藏）回退为「公开」。售价历史上允许 5=隐藏，但售价是必填项，同样回退为公开。
     * 已是 v2 的配置直接跳过，避免把新语义的「公开(1)」误当成旧「私密」。
     */
    public void migrateLegacy() {
        if (schemaVersion != null && schemaVersion >= SCHEMA_VERSION) {
            return;
        }
        if (take != null && take.getType() != null) {
            // 旧「私密(1)」与旧「隐藏(2)」都按私密处理
            take.setType(2);
        }
        fallbackHiddenItem(wholesale);
        fallbackHiddenItem(myPackage);
        fallbackHiddenItem(offer);
        fallbackHiddenItem(price);
    }

    private void fallbackHiddenItem(PriceItemSettingDTO item) {
        if (item != null && item.getType() != null && item.getType() == 5) {
            item.setType(1);
        }
    }

    /**
     * 归一化：补默认值并收口非法可见性类型
     */
    public void normalize() {
        PriceItemSettingsDTO defaultSettings = defaults();
        this.price = normalizeItem(price, defaultSettings.getPrice(), 4);
        this.take = normalizeItem(take, defaultSettings.getTake(), 4);
        this.wholesale = normalizeItem(wholesale, defaultSettings.getWholesale(), 4);
        this.myPackage = normalizeItem(myPackage, defaultSettings.getMyPackage(), 4);
        this.offer = normalizeItem(offer, defaultSettings.getOffer(), 4);
        // 5 个价格项固定展示，历史配置里的 enabled=false 一律归为 true
        this.price.setEnabled(true);
        this.take.setEnabled(true);
        this.wholesale.setEnabled(true);
        this.myPackage.setEnabled(true);
        this.offer.setEnabled(true);
        this.schemaVersion = SCHEMA_VERSION;
    }

    private PriceItemSettingDTO normalizeItem(PriceItemSettingDTO item, PriceItemSettingDTO fallback, int maxType) {
        PriceItemSettingDTO target = item == null ? fallback : item;
        if (target.getEnabled() == null) {
            target.setEnabled(fallback.getEnabled());
        }
        int type = target.getType() == null ? fallback.getType() : target.getType();
        target.setType(type < 1 || type > maxType ? fallback.getType() : type);
        if (target.getUsers() == null) {
            target.setUsers(new ArrayList<>());
        }
        if (target.getAutoFill() == null) {
            target.setAutoFill(false);
        }
        return target;
    }

    private static PriceItemSettingDTO buildItem(boolean enabled, int type) {
        PriceItemSettingDTO item = new PriceItemSettingDTO();
        item.setEnabled(enabled);
        item.setType(type);
        item.setUsers(new ArrayList<>());
        item.setAutoFill(false);
        return item;
    }
}
