package com.example.ht.shop.service;

/**
 * 微信小程序码生成服务
 *
 * @author ht
 * @since 2024-12-02
 */
public interface WxQrCodeService {

    /**
     * 生成店铺小程序码
     *
     * @param shopId 店铺ID
     * @param userId 用户ID（用于scene参数）
     * @param page 跳转页面路径（默认为店铺主页）
     * @return 小程序码图片URL
     */
    String generateShopQrCode(Long shopId, Long userId, String page);

    byte[] generateShopQrCodeBytes(Long userId, String page);

    /**
     * 生成商品/通用小程序码字节数组
     *
     * @param page  小程序页面路径
     * @param scene 场景值（扫码后通过 options.scene 获取）
     * @return 小程序码图片字节数组
     */
    byte[] generateProductQrCodeBytes(String page, String scene);

    /**
     * 获取微信Access Token（带缓存）
     *
     * @return Access Token
     */
    String getAccessToken();

    /**
     * 清除Access Token缓存
     */
    void clearAccessTokenCache();
    /**
     * 生成Short Link
     *
     * @param pageUrl 页面路径
     * @param pageTitle 页面标题
     * @return Short Link
     */
    String generateShortLink(String pageUrl, String pageTitle);
}
