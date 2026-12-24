package com.example.ht.publicapi.dto;

import com.example.ht.shop.dto.ShopRecommendProductDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 公开店铺主页 DTO（H5 短链匿名访问用）
 *
 * <p>相比 {@link com.example.ht.shop.dto.ShopHomeDTO}：</p>
 * <ul>
 *   <li>不返 userId、canManage、allowUpdate、allowToggleStatus 等店主身份字段</li>
 *   <li>返回 shopQrCode —— <b>只回读店主已存的码</b>，绝不按需触发生成（需求11.1-21）</li>
 *   <li>保留 albumVisibility / needPassword 让前端做"私密店铺"提示</li>
 * </ul>
 */
@Data
@Schema(name = "PublicShopHomeDTO", description = "公开店铺主页返回（匿名/H5 短链）")
public class PublicShopHomeDTO {
    @Schema(description = "店铺ID")
    private Long shopId;
    @Schema(description = "店铺名称")
    private String shopName;
    @Schema(description = "Logo URL")
    private String shopLogo;
    @Schema(description = "简介")
    private String shopDesc;
    @Schema(description = "营业状态 1营业/0关闭")
    private Integer status;
    @Schema(description = "Banner 图列表")
    private List<String> banner;
    @Schema(description = "Banner 图 docId 列表")
    private List<Long> bannerDocIds;
    @Schema(description = "主题")
    private String theme;
    @Schema(description = "商品排序：created=按发布时间 / updated=按更新时间")
    private String productSort;
    @Schema(description = "店铺链接后缀")
    private String shopLink;
    @Schema(description = "相册链接浏览器标题")
    private String linkTitle;
    @Schema(description = "相册链接浏览器图标")
    private String linkIcon;
    @Schema(description = "相册链接关键词")
    private String linkKeywords;
    @Schema(description = "相册链接描述")
    private String linkDescription;

    /**
     * 本次请求后缀（客户实际打开的那个相册网址后缀 = {@code requestedShopLink}）上<b>商家自己填</b>的
     * 链接信息 —— <b>不做管理端默认值回退</b>，商家没填就是 {@code null}。
     *
     * <p>为什么需要单独返回：上面的 {@code linkTitle} 等 4 个字段是"生效值"（商家自填优先、商家为空
     * 回退管理端默认值，见 {@code ShopServiceImpl#buildHomeDTO}），前端拿到后<b>无法区分</b>
     * "这是商家自己配的" 还是 "这是管理端默认值"。而 H5 链接店铺页在拿到响应后会把访客从
     * "客户打开的后缀"跳到"店铺当前后缀"（{@code my-shop/subpages/user/user.vue#syncShareShopLinkFromShopHome}），
     * 跳转后页面按当前后缀重新取一次数据，客户打开的那个后缀上配的标题就被当前后缀的值/默认值顶掉了
     * （甲方 2026-09-23 反馈「H5 打开显示标题不是配的链接标题」）。前端把这里的值记下来，
     * 跳转后优先使用，且因为它是"商家自填值"，不会用管理端默认值去覆盖当前后缀上商家真配了的值。
     *
     * <p>后备兼容：前端在字段缺失（后端未升级）时会退化为使用该后缀的生效值，语义一致。</p>
     */
    @Schema(description = "本次请求后缀上商家自填的浏览器标题（未自填为 null；不做管理端默认值回退）")
    private String requestedLinkTitle;
    @Schema(description = "本次请求后缀上商家自填的浏览器图标（未自填为 null；不做管理端默认值回退）")
    private String requestedLinkIcon;
    @Schema(description = "本次请求后缀上商家自填的关键词（未自填为 null；不做管理端默认值回退）")
    private String requestedLinkKeywords;
    @Schema(description = "本次请求后缀上商家自填的描述（未自填为 null；不做管理端默认值回退）")
    private String requestedLinkDescription;

    /**
     * 版本标记：{@code true} 表示本响应已带上 {@code requestedLink*} 这组字段。
     *
     * <p>为什么要这个恒为非 null 的标记：全局 Jackson 配置是
     * {@code spring.jackson.default-property-inclusion: non_null}（见 application.yml），
     * {@code requestedLinkTitle} 为 null（商家没自填）时整个字段会被省略，前端<b>无法</b>用
     * "字段在不在"来判断后端是否已升级。所以给一个恒定返回的标记，前端据此决定：
     * true → 用 {@code requestedLink*}（精确的"商家自填值"，不会用管理端默认值顶掉当前后缀的商家配置）；
     * false / 缺失（老后端）→ 退化为用该后缀的生效值（{@code linkTitle} 等）。</p>
     */
    @Schema(description = "本响应是否已带 requestedLink* 字段（前端区分后端是否已升级）")
    private Boolean requestedLinkMetaProvided;
    @Schema(description = "推荐商品 Top N")
    private List<ShopRecommendProductDTO> productsTopN;
    @Schema(description = "相册可见性：0=所有人可见，1=密码访问")
    private Integer albumVisibility;
    @Schema(description = "是否需要密码才能查看相册")
    private Boolean needPassword;

    /**
     * 店主昵称（公开浏览页面渲染头部用）。
     *
     * <p>仅暴露 nickname / avatar，不暴露 userId、phone、openid 等敏感字段。
     * 这样 H5 公共浏览页可以直接显示店主头像/昵称，无需再发需要登录的 /user/profile/{id} 请求。</p>
     */
    @Schema(description = "店主昵称（公开展示用）")
    private String ownerNickname;
    @Schema(description = "店主头像 URL（公开展示用）")
    private String ownerAvatar;

    /**
     * 店主当前是否为有效 VIP（需求7：店铺界面展示 VIP 标识）。
     *
     * <p>分享链接/匿名访问走的是 /public/shop/{shopLink}，该接口原本只回昵称和头像，
     * 前端拿不到 isVip 就永远不会渲染 VIP 标识。这里只暴露布尔值，
     * 不返回套餐名、等级、到期时间等敏感信息。</p>
     */
    @Schema(description = "店主是否为有效 VIP（公开展示用）")
    private Boolean ownerIsVip;

    /**
     * 店主 VIP 套餐图标 URL（公开展示用）。
     *
     * <p>取值链路与店主侧 /user/profile 一致：package_id → admin_package.icon_doc_id → 可访问 URL。
     * 未配置图标时为 null，前端回退本地打包的 /static/viptag.png。</p>
     */
    @Schema(description = "店主 VIP 图标 URL（未配置时为 null）")
    private String ownerVipIconUrl;

    @Schema(description = "店铺全部未删除商品总数（含下架）")
    private Integer totalDynamicCount;
    @Schema(description = "店铺今日上新数量")
    private Integer todayDynamicCount;
    @Schema(description = "店铺访问总次数")
    private Long shopVisitCount;

    /**
     * 店主店铺小程序码 —— <b>只读已存量，绝不触发生成</b>（需求11.1-21）。
     *
     * <p>背景：链接店铺（相册网址 / 分享进店）场景下，访客要能生成"带店主码"的分享海报，
     * 但访客既拿不到店主身份，也不应该触发微信小程序码生成。因此本字段的值只来自
     * {@code shop_info} 里店主<b>已经存在</b>的码：</p>
     * <ul>
     *   <li>{@code shop_qr_code_doc_id} 非空 → 由 {@code sysDocService.resolveAccessUrl(...)} 解析出的 URL
     *       （与店主侧 {@code GET /shop/my-shop/link-info}、{@code ShopHomeDTO} 完全同一口径）；</li>
     *   <li>否则取 {@code shop_qr_code} 存量字符串（自动生成时代码里存的是
     *       {@code /uploads/qrcode/user/{userId}/...png} 这类相对路径，前端按既有规则拼成可访问地址）；</li>
     *   <li>两者都为空 → 返回 {@code null}，前端渲染"暂无法生成二维码"的明确空态。</li>
     * </ul>
     *
     * <p><b>维护约束</b>：本字段所在的接口是匿名可访问的（{@code /public/**}）。
     * 一旦有人在这里"顺手"按需生成小程序码，这个接口就变成公开的微信码生成入口，
     * 会被刷配额。任何生成动作都只能留在需要登录的店主侧接口里
     * （{@code POST /shop/generate-qrcode}、{@code POST /shop/generate-qrcode/base64}）。</p>
     */
    @Schema(description = "店主店铺小程序码（只读：仅返回店主已存的码，未生成过则为 null；本接口不触发生成）")
    private String shopQrCode;

    /**
     * 需求11.1-26：链接店铺（相册网址）访客按钮登录模式。
     *
     * <p>1=需要登录（访客点按钮弹登录引导，默认）；2=跳转小程序对应界面。</p>
     */
    @Schema(description = "访客按钮登录模式：1=需要登录（默认），2=跳转小程序对应界面")
    private Integer buttonLoginMode;
    @Schema(description = "模式2 跳转的目标小程序 appId")
    private String buttonJumpAppId;
    @Schema(description = "模式2 各按钮对应的目标小程序路径（action → 路径）")
    private Map<String, String> buttonJumpPaths;

    /**
     * 店铺招牌配置（需求三-9「列表头部复用店铺装修头部样式」）。
     *
     * <p><b>为什么需要这个字段</b>：宝贝列表页（{@code subpages/productList/productList.vue}）
     * 与时间组页要"复用店铺装修头部"，但装修配置原先只能通过
     * {@code GET /shop/decorate/{shopId}} 获取，而该接口<b>需要登录</b>（匿名 401）。
     * 外链 Web 店铺的访客没有 token，因此拿不到门头数据，只能显示原生导航栏 + 搜索条，
     * 与店铺页的装修门头完全两套。</p>
     *
     * <p><b>返回形态</b>：直接返回<b>已解析的 JSON 对象</b>（不是 JSON 字符串）。
     * 店铺页从 {@code /shop/decorate/{id}} 拿到的是字符串、要自己 {@code JSON.parse}，
     * 这里在服务端解析好，前端可直接绑定到 {@code ShopDecorateView} 的 {@code :sign-board}。</p>
     *
     * <p><b>安全性</b>：招牌是店铺对外的展示内容（背景图/头像/昵称/统计），本就用于公开展示，
     * 不含店主 userId、手机号、openid 等敏感字段。未配置装修时为 {@code null}。</p>
     */
    @Schema(description = "店铺招牌配置（已解析的 JSON 对象；未配置为 null）")
    private Object signBoard;

    /**
     * 装修模块列表（需求三-9）。
     *
     * <p><b>已做隐私过滤</b>：服务端会剔除 {@code privacyType == "private"} 的模块
     * （店主在装修时设为"不公开"的模块），只下发公开模块，
     * 与前端 {@code ShopDecorateView.vue} 的可见性判断同口径。</p>
     *
     * <p><b>使用方</b>：宝贝页当前只复用"头部"，会把 {@code module-list} 传空数组，
     * 避免整排装修模块挤占商品列表；保留本字段是为了让后续页面（时间组页等）
     * 也能按需渲染模块区，不必再扩接口。</p>
     *
     * <p>未配置装修或全部模块均为私有时返回空数组。</p>
     */
    @Schema(description = "装修模块列表（已过滤 private 模块；未配置为空数组）")
    private List<Object> moduleList;
}
