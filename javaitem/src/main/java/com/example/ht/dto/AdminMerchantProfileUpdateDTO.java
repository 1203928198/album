package com.example.ht.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 管理后台商家资料编辑 DTO
 *
 * <p>字段来源：管理端 <code>src/views/user/merchant/index.vue</code> 两处提交口
 * <ul>
 *   <li>submitMerchantForm（:513-526，编辑商家信息对话框）</li>
 *   <li>submitStatusChange（:474-478，启用/禁用对话框）</li>
 * </ul>
 * 两者都提交到同一个端点 PUT /admin/merchant/{merchantId}。</p>
 *
 * <p><b>可落库字段</b>（数据模型依据）：
 * <ul>
 *   <li>{@code phone/email/avatar/nickname} → sys_user（User.java:33-64 phone/email/avatar_url/nickname）</li>
 *   <li>{@code status} → sys_user.status（User.java:45-46，1=启用/0=禁用；
 *       前端传的是中文「正常/禁用」，见 index.vue:137-140、:477）</li>
 *   <li>{@code shopName/shopAvatar} → shop_info.shop_name/shop_logo（ShopInfo.java:15,18）</li>
 *   <li>{@code address} → merchant_onboard.address（MerchantOnboard.java:65）</li>
 * </ul>
 * <b>接收但当前数据模型无对应列、据此忽略的字段</b>：{@code balance}/{@code membershipLevel}/
 * {@code productCount}/{@code username}（User 实体无 balance、membershipLevel、productCount 列，
 * 见 User.java 字段清单；用户名非编辑项）。它们保留在 DTO 里一是避免管理端提交体反序列化失败，
 * 二是把差异显式化而不是静默丢弃。</p>
 *
 * @author ht
 * @since 2024-01-01
 */
@Data
public class AdminMerchantProfileUpdateDTO {

    /**
     * 商家ID（merchant_onboard.id，与 GET /admin/merchant/list 返回的 id 同源）；
     * 路径变量 {merchantId} 优先，body 里的该字段做兼容。
     */
    private Long id;

    /**
     * 手机号 → sys_user.phone
     */
    private String phone;

    /**
     * 邮箱 → sys_user.email
     */
    private String email;

    /**
     * 头像URL（POST /admin/merchant/avatar 返回的 url）→ sys_user.avatar_url
     */
    private String avatar;

    /**
     * 店铺名称 → shop_info.shop_name
     */
    private String shopName;

    /**
     * 店铺头像URL → shop_info.shop_logo
     */
    private String shopAvatar;

    /**
     * 地址 → merchant_onboard.address
     */
    private String address;

    /**
     * 状态，管理端传中文：「正常」→ sys_user.status=1，「禁用」→ 0；也兼容传 "1"/"0"
     */
    private String status;

    /**
     * 状态变更原因（仅记录日志，无落库列）
     */
    private String statusReason;

    /**
     * 编辑原因（仅记录日志，无落库列）
     */
    private String reason;

    /**
     * 昵称 → sys_user.nickname（管理端 submitMerchantForm 提交的 key 是 nickName，见下方 setter 别名）
     */
    private String nickname;

    /**
     * 昵称兼容入参：管理端 dialog 提交的 JSON key 是 <code>nickName</code>
     * （views/user/merchant/index.vue:524），与 nickname 同义。
     * 这里用 setter 别名接收，避免在同一 DTO 里同时出现 nickname/nickName 两个字段
     * （Lombok 对 getNickName 的生成会与 nickname 的 getNickname 冲突，实测编译报“找不到符号 getNickName()”）。
     */
    public void setNickName(String nickName) {
        if (!org.springframework.util.StringUtils.hasText(this.nickname)) {
            this.nickname = nickName;
        }
    }

    /**
     * 用户名（管理端提交；用户名不允许在后台编辑 → 忽略）
     */
    private String username;

    /**
     * 会员等级（当前数据模型无对应列 → 忽略）
     */
    private String membershipLevel;

    /**
     * 账户余额（当前数据模型无对应列 → 忽略；余额变更走钱包模块）
     */
    private BigDecimal balance;

    /**
     * 商品数量（当前数据模型无对应列 → 忽略；为商品表派生统计值）
     */
    private Integer productCount;
}
