package com.example.ht.user.service;

import com.example.ht.user.dto.AiSettingsDTO;
import com.example.ht.user.dto.PriceItemSettingsDTO;
import com.example.ht.user.dto.ProductSettingsDTO;
import com.example.ht.user.dto.InventoryDisplaySettingsDTO;

public interface UserSettingsService {
    AiSettingsDTO getAiSettings(Long userId);

    boolean saveAiSettings(Long userId, AiSettingsDTO settings);

    ProductSettingsDTO getProductSettings(Long userId);
    ProductSettingsDTO getPriceSettings(Long userId);

    boolean saveProductSettings(Long userId, ProductSettingsDTO settings);
    boolean savePriceSettings(Long userId, ProductSettingsDTO settings);

    /**
     * 获取价格管理（店铺级）配置，未配置时返回默认值（售价启用，其余未启用）
     */
    PriceItemSettingsDTO getPriceItemSettings(Long userId);

    /**
     * 保存价格管理（店铺级）配置
     */
    boolean savePriceItemSettings(Long userId, PriceItemSettingsDTO settings);

    String getSettingValue(Long userId, String type, String key);

    boolean saveSetting(Long userId, String type, String key, String value);
    boolean saveInventoryDisplaySettings(Long userId, InventoryDisplaySettingsDTO settings);
}
