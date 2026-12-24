package com.example.ht.user.service.impl;

import com.example.ht.user.dto.AiSettingsDTO;
import com.example.ht.user.dto.PriceItemSettingsDTO;
import com.example.ht.user.dto.ProductSettingsDTO;
import com.example.ht.user.dto.InventoryDisplaySettingsDTO;
import com.example.ht.user.entity.UserSettings;
import com.example.ht.user.mapper.UserSettingsMapper;
import com.example.ht.user.service.UserSettingsService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserSettingsServiceImpl implements UserSettingsService {

    private static final String PRICE_ITEM_SETTING_TYPE = "price";
    private static final String PRICE_ITEM_SETTING_KEY = "priceItemConfig";

    private final UserSettingsMapper userSettingsMapper;
    private final ObjectMapper objectMapper;

    @Override
    public AiSettingsDTO getAiSettings(Long userId) {
        log.debug("获取用户AI设置，userId: {}", userId);

        AiSettingsDTO defaultSettings = new AiSettingsDTO();
        defaultSettings.setBarcodeEnabled(false);
        defaultSettings.setProductCodeEnabled(false);

        List<UserSettings> settings = userSettingsMapper.selectByUserIdAndType(userId, "ai");
        if (settings.isEmpty()) {
            return defaultSettings;
        }

        try {
            Map<String, String> settingMap = new HashMap<>();
            for (UserSettings setting : settings) {
                settingMap.put(setting.getSettingKey(), setting.getSettingValue());
            }

            AiSettingsDTO aiSettings = new AiSettingsDTO();
            aiSettings.setBarcodeEnabled("true".equals(settingMap.get("barcodeEnabled")));
            aiSettings.setProductCodeEnabled("true".equals(settingMap.get("productCodeEnabled")));

            return aiSettings;
        } catch (Exception e) {
            log.error("解析AI设置失败，userId: {}", userId, e);
            return defaultSettings;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveAiSettings(Long userId, AiSettingsDTO settings) {
        log.info("保存用户AI设置，userId: {}, settings: {}", userId, settings);

        try {
            saveSetting(userId, "ai", "barcodeEnabled",
                    String.valueOf(settings.getBarcodeEnabled()));
            saveSetting(userId, "ai", "productCodeEnabled",
                    String.valueOf(settings.getProductCodeEnabled()));

            log.info("AI设置保存成功，userId: {}", userId);
            return true;
        } catch (Exception e) {
            log.error("保存AI设置失败，userId: {}", userId, e);
            return false;
        }
    }

    @Override
    public ProductSettingsDTO getProductSettings(Long userId) {
        log.debug("获取用户商品发布设置，userId: {}", userId);

        ProductSettingsDTO defaultSettings = new ProductSettingsDTO();
        defaultSettings.setHideDescPrice(false);
        defaultSettings.setAutoFillPrice(false);
        defaultSettings.setHideContact(false);

        List<UserSettings> settings = userSettingsMapper.selectByUserIdAndType(userId, "product");
        if (settings.isEmpty()) {
            return defaultSettings;
        }

        try {
            Map<String, String> settingMap = new HashMap<>();
            for (UserSettings setting : settings) {
                settingMap.put(setting.getSettingKey(), setting.getSettingValue());
            }

            ProductSettingsDTO productSettings = new ProductSettingsDTO();
            productSettings.setHideDescPrice("true".equals(settingMap.get("hideDescPrice")));
            productSettings.setAutoFillPrice("true".equals(settingMap.get("autoFillPrice")));
            productSettings.setHideContact("true".equals(settingMap.get("hideContact")));
            productSettings.setHideContactWay("true".equals(settingMap.get("hideContactWay")));
            return productSettings;
        } catch (Exception e) {
            log.error("解析商品设置失败，userId: {}", userId, e);
            return defaultSettings;
        }
    }
    @Override
    public ProductSettingsDTO getPriceSettings(Long userId) {
        log.debug("获取用户商品发布设置，userId: {}", userId);

        ProductSettingsDTO defaultSettings = new ProductSettingsDTO();
        defaultSettings.setHideDescPrice(false);
        defaultSettings.setAutoFillPrice(false);
        defaultSettings.setHideContact(false);

        List<UserSettings> settings = userSettingsMapper.selectByUserIdAndType(userId, "price");
        if (settings.isEmpty()) {
            return defaultSettings;
        }

        try {
            Map<String, String> settingMap = new HashMap<>();
            for (UserSettings setting : settings) {
                settingMap.put(setting.getSettingKey(), setting.getSettingValue());
            }

            ProductSettingsDTO productSettings = new ProductSettingsDTO();
            productSettings.setPriceShielding("true".equals(settingMap.get("priceShielding")));
            productSettings.setPriceExtraction("true".equals(settingMap.get("priceExtraction")));
            return productSettings;
        } catch (Exception e) {
            log.error("解析商品设置失败，userId: {}", userId, e);
            return defaultSettings;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveProductSettings(Long userId, ProductSettingsDTO settings) {
        log.info("保存用户商品发布设置，userId: {}, settings: {}", userId, settings);

        try {
            saveSetting(userId, "product", "hideDescPrice",
                    String.valueOf(settings.getHideDescPrice()));
            saveSetting(userId, "product", "autoFillPrice",
                    String.valueOf(settings.getAutoFillPrice()));
            saveSetting(userId, "product", "hideContact",
                    String.valueOf(settings.getHideContact()));
            saveSetting(userId, "product", "hideContactWay",
                    String.valueOf(settings.getHideContactWay()));

            log.info("商品发布设置保存成功，userId: {}", userId);
            return true;
        } catch (Exception e) {
            log.error("保存商品发布设置失败，userId: {}", userId, e);
            return false;
        }
    }
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean savePriceSettings(Long userId, ProductSettingsDTO settings) {
        log.info("保存用户商品发布设置，userId: {}, settings: {}", userId, settings);

        try {
            saveSetting(userId, "price", "priceShielding",
                    String.valueOf(settings.getPriceShielding()));
            saveSetting(userId, "price", "priceExtraction",
                    String.valueOf(settings.getPriceExtraction()));

            log.info("商品发布设置保存成功，userId: {}", userId);
            return true;
        } catch (Exception e) {
            log.error("保存商品发布设置失败，userId: {}", userId, e);
            return false;
        }
    }

    @Override
    public String getSettingValue(Long userId, String type, String key) {
        log.debug("获取用户设置值，userId: {}, type: {}, key: {}", userId, type, key);

        UserSettings setting = userSettingsMapper.selectByKey(userId, type, key);
        return setting != null ? setting.getSettingValue() : null;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveSetting(Long userId, String type, String key, String value) {
        log.debug("保存用户设置，userId: {}, type: {}, key: {}, value: {}", userId, type, key, value);

        UserSettings setting = userSettingsMapper.selectByKey(userId, type, key);

        if (setting == null) {
            // 新增
            setting = new UserSettings();
            setting.setUserId(userId);
            setting.setSettingType(type);
            setting.setSettingKey(key);
            setting.setSettingValue(value);
            setting.setCreateTime(LocalDateTime.now());
            setting.setUpdateTime(LocalDateTime.now());

            return userSettingsMapper.insert(setting) > 0;
        } else {
            // 更新
            setting.setSettingValue(value);
            setting.setUpdateTime(LocalDateTime.now());

            return userSettingsMapper.updateById(setting) > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveInventoryDisplaySettings(Long userId, InventoryDisplaySettingsDTO settings) {
        boolean saved = saveSetting(userId, "display", "inventoryDisplayMode", settings.getMode());
        if (!saved && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        }
        return saved;
    }

    @Override
    public PriceItemSettingsDTO getPriceItemSettings(Long userId) {
        String value = getSettingValue(userId, PRICE_ITEM_SETTING_TYPE, PRICE_ITEM_SETTING_KEY);
        if (value == null || value.trim().isEmpty()) {
            return PriceItemSettingsDTO.defaults();
        }

        try {
            PriceItemSettingsDTO settings = objectMapper.readValue(value, PriceItemSettingsDTO.class);
            // 历史配置（无 schemaVersion）在内存里按旧语义换算，不改库
            settings.migrateLegacy();
            settings.normalize();
            return settings;
        } catch (Exception e) {
            log.error("解析价格项配置失败，userId: {}", userId, e);
            return PriceItemSettingsDTO.defaults();
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean savePriceItemSettings(Long userId, PriceItemSettingsDTO settings) {
        PriceItemSettingsDTO target = settings == null ? PriceItemSettingsDTO.defaults() : settings;
        // 老版本小程序提交的配置不带宽版本号，按旧语义换算后再落库（写入即为 v2）
        target.migrateLegacy();
        target.normalize();

        try {
            String value = objectMapper.writeValueAsString(target);
            boolean saved = saveSetting(userId, PRICE_ITEM_SETTING_TYPE, PRICE_ITEM_SETTING_KEY, value);
            if (!saved && TransactionSynchronizationManager.isActualTransactionActive()) {
                TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            }
            return saved;
        } catch (Exception e) {
            log.error("保存价格项配置失败，userId: {}", userId, e);
            return false;
        }
    }
}
