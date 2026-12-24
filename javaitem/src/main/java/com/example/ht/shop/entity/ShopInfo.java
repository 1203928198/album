package com.example.ht.shop.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.util.Date;
import java.time.LocalDateTime;

@Data
@TableName("shop_info")
public class ShopInfo {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String shopName;
    @TableField(updateStrategy = FieldStrategy.IGNORED)
    private Integer baseVisitCount;
    private String shopLogo;
    private Long shopLogoDocId;
    private String shopDesc;
    private String shopLink;
    @TableField(updateStrategy = FieldStrategy.IGNORED)  // 重要：允许更新为null
    private String customDomain;
    @TableField(updateStrategy = FieldStrategy.IGNORED)
    private String customDomainProtocol;
    @TableField(updateStrategy = FieldStrategy.IGNORED)
    private Long customDomainCertDocId;
    @TableField(updateStrategy = FieldStrategy.IGNORED)
    private Long customDomainPrivateKeyDocId;
    @TableField(updateStrategy = FieldStrategy.IGNORED)
    private String customDomainAuditStatus;
    @TableField(updateStrategy = FieldStrategy.IGNORED)
    private String customDomainAuditReason;
    @TableField(updateStrategy = FieldStrategy.IGNORED)
    private LocalDateTime customDomainAuditTime;
    @TableField(updateStrategy = FieldStrategy.IGNORED)
    private String customDomainDeployStatus;
    @TableField(updateStrategy = FieldStrategy.IGNORED)
    private String customDomainDeployReason;
    @TableField(updateStrategy = FieldStrategy.IGNORED)
    private LocalDateTime customDomainDeployTime;
    private String shopQrCode;
    private Long shopQrCodeDocId;
    private Integer shopStatus; // 0关闭/1营业
    private Integer isVerified;
    private String bannerJson; // JSON 数组字符串
    private String theme;
    /** 商品排序：created=按发布时间 / updated=按更新时间（null 时前端按 updated 处理） */
    private String productSort;

    /**
     * 店铺级访客按钮登录模式（需求 8）。
     *
     * <p>NULL=跟随平台默认；1=需要登录（弹 Web 登录引导）；2=跳转小程序。
     * 允许显式更新为 null，用于小程序端选择“跟随平台默认”时清除店铺覆盖。</p>
     */
    @TableField(updateStrategy = FieldStrategy.IGNORED)
    private Integer buttonLoginMode;

    /** 店铺级跳转小程序 appId；NULL/空表示跟随平台默认。 */
    @TableField(updateStrategy = FieldStrategy.IGNORED)
    private String buttonJumpAppId;

    /** 店铺级 action→小程序路径 JSON；NULL/空表示跟随平台默认。 */
    @TableField(updateStrategy = FieldStrategy.IGNORED)
    private String buttonJumpPaths;

    private Date createTime;
    private Date updateTime;

    /**
     * 仅管理端「检测」接口回传用：本次检测的校验结论是否通过。非数据库字段。
     * 人工审核模式下用它区分「校验通过但等人工审核」与「校验未通过」，避免管理端把两者都当失败。
     */
    @TableField(exist = false)
    private Boolean checkPassed;

    /**
     * 仅管理端「检测」接口回传用：本次检测是否已自动完成审核并创建了部署任务。非数据库字段。
     * 人工审核模式（audit_mode=MANUAL）下恒为 false —— 检测不再等同于审核通过。
     */
    @TableField(exist = false)
    private Boolean autoApproved;

    // ==================== 管理端「域名绑定列表」展示字段（非数据库字段） ====================
    // 甲方第 10 条「域名绑定列表显示用户头像」：/admin/shop-link-domains/submissions 直接返回
    // ShopInfo 实体，而头像在 sys_user（avatar_doc_id/avatar_url/avatar_name）上，
    // 因此用本仓库既有写法（@TableField(exist = false)，见上面的 checkPassed/autoApproved）
    // 追加两个只读展示字段，由 AdminShopLinkDomainConfigController 用既有工具
    // UserAvatarResolver 批量解析后回填 —— 不加表列、不改 SQL、不加新工具类。
    // MyBatis-Plus 的 insert/updateById/selectList 完全忽略这两个字段。

    /** 店主用户头像（可访问 URL；解析顺序：头像文档URL &gt; avatar_url &gt; avatar_name）；取不到为 null */
    @TableField(exist = false)
    private String userAvatar;

    /** 店主昵称（sys_user.nickname，为空时回退 username）；取不到为 null */
    @TableField(exist = false)
    private String userNickname;
}

