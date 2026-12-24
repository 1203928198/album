package com.example.ht.shop.service;

import com.example.ht.common.PageList;
import com.example.ht.shop.dto.ShopBackgroundResource;
import com.example.ht.shop.dto.ShopHeaderDTO;
import com.example.ht.shop.dto.ShopHomeDTO;
import com.example.ht.shop.dto.ShopProductDTO;

import java.util.List;

public interface ShopService {
    ShopHomeDTO homeByLink(String link, Long currentUserId);
    ShopHomeDTO homeMine(Long currentUserId);
    ShopHeaderDTO headerByUserId(Long userId);
    ShopHeaderDTO headerByLink(String link);
    ShopBackgroundResource backgroundByUserId(Long userId);
    ShopBackgroundResource backgroundByLink(String link);

    PageList<ShopProductDTO> products(Long shopId, int page, int size, String sort, String kw);

    void update(Long currentUserId, String shopName, String shopLogo, String shopDesc, java.util.List<String> banner, String theme, java.util.List<Long> recommendProductIds);

    void updateStatus(Long currentUserId, Integer status);
    
    /**
     * 批量更新推荐商品
     * 
     * @param currentUserId 当前用户ID
     * @param recommendProductIds 推荐商品ID列表
     */
    void updateRecommendProducts(Long currentUserId, java.util.List<Long> recommendProductIds);
    
    /**
     * 清空推荐商品
     * 
     * @param currentUserId 当前用户ID
     */
    void clearRecommendProducts(Long currentUserId);
    
    /**
     * 更新店铺基础信息（包含shopLink和customDomain校验）
     * 
     * @param currentUserId 当前用户ID
     * @param shopName 店铺名称
     * @param shopLogo 店铺logo
     * @param shopDesc 店铺描述
     * @param shopLink 店铺链接
     * @param customDomain 自定义域名
     * @param banner banner图片列表
     * @param theme 主题
     * @param productSort 商品排序：created=按发布时间 / updated=按更新时间
     * @param recommendProductIds 推荐商品ID列表
     */
    void updateWithValidation(Long currentUserId, String shopName, String shopLogo, Long shopLogoDocId, Long shopQrCodeDocId, String shopDesc,
                              String shopLink, String linkTitle, String linkIcon, String linkKeywords, String linkDescription,
                              String customDomain, String customDomainProtocol, Long customDomainCertDocId,
                              Long customDomainPrivateKeyDocId, Boolean unbindDomain,
                              List<String> banner, List<Long> bannerDocIds, String theme, String productSort, List<Long> recommendProductIds);
    
    /**
     * 校验店铺链接是否可用
     * 
     * @param shopLink 店铺链接
     * @param excludeUserId 排除的用户ID（用于更新场景）
     * @return 校验结果
     */
    com.example.ht.shop.service.ShopLinkValidationService.ValidationResult validateShopLink(String shopLink, Long excludeUserId);
    
    /**
     * 校验自定义域名是否可用
     *
     * @param customDomain 自定义域名
     * @param excludeUserId 排除的用户ID（用于更新场景）
     * @return 校验结果
     */
    com.example.ht.shop.service.ShopLinkValidationService.ValidationResult validateCustomDomain(String customDomain, Long excludeUserId);

    /**
     * 生成并保存店铺小程序码
     *
     * @param userId 用户ID
     * @return 小程序码图片URL
     */
    String generateAndSaveQrCode(Long userId);
    String generateAndSaveQrCodeBase64(Long userId);

    /**
     * 生成唯一的随机店铺链接后缀
     *
     * @return 随机链接后缀（8位字母数字组合）
     */
    String generateRandomShopLink();
    /**
     * 生成店铺Short Link
     *
     * @param userId 用户ID
     * @return Short Link
     */
    String generateShortLink(Long userId);

    /**
     * 生成 Short Link（支持指定商品）。
     *
     * <p>需求背景：「修复小程序商品链接跳转聚合页」。前端原先自己拼
     * `#小程序://名称/标题/路径`，名称是硬编码的，且所有商品拼出来都一样，
     * 点开只会落到固定页面。改为调用微信官方 genwxashortlink 接口：
     * 微信按 accessToken 对应的小程序自动识别，**前端与后端都不再需要知道小程序名称**。</p>
     *
     * <p>兼容性：productId 为空时行为与 {@link #generateShortLink(Long)} 完全一致（店铺页），
     * 老调用方（ShareModal 的「复制链接」）不受影响。</p>
     *
     * @param userId    当前登录用户ID（分享发起人），不能为空
     * @param productId 商品ID；为空则生成店铺链接
     * @return Short Link（形如 `#小程序://...`，由微信返回）
     */
    String generateShortLink(Long userId, Long productId);

    /**
     * 批量生成商品 Short Link（批量分享「链接分享 / 文案带链接」用）。
     *
     * <p>【2026-10-31 新增｜需求「修复小程序商品链接跳转聚合页；完善分享好友、朋友圈、微信收藏、
     * 复制链接能力」·批量分享路径】</p>
     *
     * <p>为什么需要批量入口：批量分享一次最多勾选 60 个商品，链接必须<b>逐商品</b>生成
     * （落在该商品详情页，而不是店铺聚合页）。逐条调用单条接口会有两个问题：
     * ① 60 条串行请求微信 {@code genwxashortlink}（无缓存时 200~800ms/条），耗时几十秒；
     * ② 微信侧对短链接口有频率限制，集中调用容易被限流而整批失败。
     * 因此由本方法统一做「去重 + 截断上限 + 并发生成 + Redis 缓存」。</p>
     *
     * <p>失败语义：<b>单条失败不抛异常</b>，该条的 {@code link} 为空、{@code error} 带原因，
     * 调用方据此前端降级（该商品文案不带链接继续分享），不影响整批。只有 userId 为空等
     * 参数级错误才抛 {@link IllegalArgumentException}。</p>
     *
     * @param userId     当前登录用户ID（分享发起人），不能为空
     * @param productIds 商品ID列表；为空返回空列表；内部会去重、去 null 并截断到 60 个
     * @return 与入参顺序一致的逐条结果（失败的条目在列表中保留，link 为空）
     */
    java.util.List<com.example.ht.shop.dto.ShopShortLinkItemDTO> generateShortLinks(Long userId, java.util.List<Long> productIds);
}
