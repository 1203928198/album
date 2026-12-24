package com.example.ht.shop.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.entity.ShopLinkHistory;
import com.example.ht.shop.mapper.ShopLinkHistoryMapper;
import com.example.ht.shop.mapper.ShopInfoMapper;
import com.example.ht.shop.service.ShopLinkValidationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 店铺链接校验服务实现类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShopLinkValidationServiceImpl implements ShopLinkValidationService {
    
    private final ShopInfoMapper shopInfoMapper;
    private final ShopLinkHistoryMapper shopLinkHistoryMapper;
    
    /**
     * shopLink格式校验规则：3-20字符，只允许字母数字下划线，不能以数字开头
     */
    private static final Pattern SHOP_LINK_PATTERN = Pattern.compile("^[a-zA-Z_][a-zA-Z0-9_]{2,19}$");
    
    /**
     * 域名格式校验规则：标准域名格式
     */
    private static final Pattern DOMAIN_PATTERN = Pattern.compile(
        "^[a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?(\\.[a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?)*$"
    );
    
    /**
     * 保留关键词，不允许作为店铺链接。
     *
     * 【2026-10-30 需求「部分店铺首次打开，异常弹出登录界面」】
     * 补进 "pages" / "subpages" / "uni_modules"：
     * 这三个是前端 H5 的 uni-app 路由首段（前端 utils/h5ShopEntry.js 曾把它们当"保留段"，
     * 于是后缀恰好是 pages 的店铺，其相册网址 https://域名/pages 会被前端判成"不是店铺入口"，
     * 游客首次打开就被丢到登录页）。前端已去掉这个误判，这里再从绑定侧堵住，
     * 保证以后不会再产生这类"前后端判定不一致"的后缀。
     */
    private static final Set<String> RESERVED_KEYWORDS = new HashSet<>(Arrays.asList(
        "admin", "api", "www", "m", "wap", "mobile", "static", "assets", "public",
        "system", "root", "user", "test", "demo", "help", "support", "service",
        "about", "contact", "login", "register", "shop", "store", "mall", "buy",
        "pay", "order", "cart", "checkout", "search", "product", "goods", "category",
        "brand", "news", "blog", "forum", "ftp", "mail", "email", "download",
        "upload", "file", "image", "video", "audio", "css", "js", "javascript",
        "html", "xml", "json", "php", "asp", "jsp", "servlet", "action",
        // 前端路由/构建目录名，不能作为店铺后缀（见方法上方注释）
        "pages", "subpages", "uni_modules"
    ));
    
    @Override
    public ValidationResult validateLinkFormat(String shopLink) {
        if (!StringUtils.hasText(shopLink)) {
            return ValidationResult.failure("SHOP_LINK_EMPTY", "店铺链接不能为空");
        }
        
        shopLink = shopLink.trim().toLowerCase();
        
        // 长度校验
        if (shopLink.length() < 3) {
            return ValidationResult.failure("SHOP_LINK_TOO_SHORT", "店铺链接长度不能少于3个字符");
        }
        
        if (shopLink.length() > 20) {
            return ValidationResult.failure("SHOP_LINK_TOO_LONG", "店铺链接长度不能超过20个字符");
        }
        
        // 格式校验
        if (!SHOP_LINK_PATTERN.matcher(shopLink).matches()) {
            return ValidationResult.failure("SHOP_LINK_INVALID_FORMAT", 
                "店铺链接格式无效，只能包含字母、数字和下划线，且不能以数字开头");
        }
        
        // 保留关键词校验
        if (RESERVED_KEYWORDS.contains(shopLink)) {
            return ValidationResult.failure("SHOP_LINK_RESERVED", 
                "店铺链接不能使用系统保留关键词");
        }
        
        return ValidationResult.success();
    }
    
    @Override
    public ValidationResult validateLinkUniqueness(String shopLink, Long excludeUserId) {
        if (!StringUtils.hasText(shopLink)) {
            return ValidationResult.failure("SHOP_LINK_EMPTY", "店铺链接不能为空");
        }
        
        shopLink = shopLink.trim().toLowerCase();
        
        try {
            LambdaQueryWrapper<ShopInfo> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(ShopInfo::getShopLink, shopLink);
            
            // 排除当前用户（用于更新场景）
            if (excludeUserId != null) {
                wrapper.ne(ShopInfo::getUserId, excludeUserId);
            }
            
            ShopInfo existingShop = shopInfoMapper.selectOne(wrapper);
            
            if (existingShop != null) {
                return ValidationResult.failure("SHOP_LINK_DUPLICATE", 
                    "店铺链接已被使用，请选择其他链接");
            }

            LambdaQueryWrapper<ShopLinkHistory> historyWrapper = new LambdaQueryWrapper<>();
            historyWrapper.eq(ShopLinkHistory::getShopLink, shopLink);
            if (excludeUserId != null) {
                historyWrapper.ne(ShopLinkHistory::getUserId, excludeUserId);
            }

            ShopLinkHistory existingHistory = shopLinkHistoryMapper.selectOne(historyWrapper);
            if (existingHistory != null) {
                return ValidationResult.failure("SHOP_LINK_DUPLICATE",
                    "店铺链接已被使用，请选择其他链接");
            }
            
            return ValidationResult.success();
            
        } catch (Exception e) {
            log.error("校验店铺链接唯一性时发生异常", e);
            return ValidationResult.failure("SHOP_LINK_CHECK_ERROR", 
                "校验店铺链接时发生错误，请稍后重试");
        }
    }
    
    @Override
    public ValidationResult validateDomainFormat(String customDomain) {
        if (!StringUtils.hasText(customDomain)) {
            // 自定义域名可以为空
            return ValidationResult.success();
        }
        
        customDomain = customDomain.trim().toLowerCase();
        
        // 长度校验
        if (customDomain.length() > 253) {
            return ValidationResult.failure("DOMAIN_TOO_LONG", "自定义域名长度不能超过253个字符");
        }
        
        // 格式校验
        if (!DOMAIN_PATTERN.matcher(customDomain).matches()) {
            return ValidationResult.failure("DOMAIN_INVALID_FORMAT", 
                "自定义域名格式无效，请输入有效的域名格式");
        }
        
        // 不能使用系统域名
        if (customDomain.contains("localhost") || customDomain.contains("127.0.0.1") 
            || customDomain.contains("0.0.0.0")) {
            return ValidationResult.failure("DOMAIN_SYSTEM_RESERVED", 
                "不能使用系统保留域名");
        }
        
        return ValidationResult.success();
    }
    
    @Override
    public ValidationResult validateDomainUniqueness(String customDomain, Long excludeUserId) {
        if (!StringUtils.hasText(customDomain)) {
            // 自定义域名可以为空
            return ValidationResult.success();
        }
        
        customDomain = customDomain.trim().toLowerCase();
        
        try {
            LambdaQueryWrapper<ShopInfo> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(ShopInfo::getCustomDomain, customDomain);
            
            // 排除当前用户（用于更新场景）
            if (excludeUserId != null) {
                wrapper.ne(ShopInfo::getUserId, excludeUserId);
            }
            
            ShopInfo existingShop = shopInfoMapper.selectOne(wrapper);
            
            if (existingShop != null) {
                return ValidationResult.failure("DOMAIN_DUPLICATE", 
                    "自定义域名已被使用，请选择其他域名");
            }
            
            return ValidationResult.success();
            
        } catch (Exception e) {
            log.error("校验自定义域名唯一性时发生异常", e);
            return ValidationResult.failure("DOMAIN_CHECK_ERROR", 
                "校验自定义域名时发生错误，请稍后重试");
        }
    }
    
    @Override
    public ValidationResult validateShopLink(String shopLink, Long excludeUserId) {
        // 格式校验
        ValidationResult formatResult = validateLinkFormat(shopLink);
        if (!formatResult.isValid()) {
            return formatResult;
        }
        
        // 唯一性校验
        ValidationResult uniquenessResult = validateLinkUniqueness(shopLink, excludeUserId);
        if (!uniquenessResult.isValid()) {
            return uniquenessResult;
        }
        
        return ValidationResult.success();
    }
    
    @Override
    public ValidationResult validateCustomDomain(String customDomain, Long excludeUserId) {
        // 格式校验
        ValidationResult formatResult = validateDomainFormat(customDomain);
        if (!formatResult.isValid()) {
            return formatResult;
        }
        
        // 唯一性校验
        ValidationResult uniquenessResult = validateDomainUniqueness(customDomain, excludeUserId);
        if (!uniquenessResult.isValid()) {
            return uniquenessResult;
        }
        
        return ValidationResult.success();
    }
}
