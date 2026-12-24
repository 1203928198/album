package com.example.ht.newdata.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 卡密信息表
 *
 * @author BlackJack
 * @date 2026-01-12
 * @update BlackJack 2026-01-12 增加 batchNo, usedTime, expireTime 字段
 */
@Data
@TableName("admin_card_secret")
public class AdminCardSecret implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 状态：未激活 */
    public static final int ACTIVATED_NO = 0;
    /** 状态：已激活 */
    public static final int ACTIVATED_YES = 1;

    /** 卡密类型：会员卡密 */
    public static final int CARD_TYPE_MEMBERSHIP = 1;
    /** 卡密类型：代理商卡密 */
    public static final int CARD_TYPE_AGENT = 2;

    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 会员ID（关联会员表主键） */
    @TableField("member_id")
    private Long memberId;

    /** 代理商ID（关联代理商表主键） */
    @TableField("agent_id")
    private Long agentId;

    /** 批次号 */
    @TableField("batch_no")
    private String batchNo;

    /** 关联会员套餐表ID（关联套餐表主键） */
    @TableField("package_id")
    private Long packageId;

    /** 所属用户ID（关联用户表主键，如购买者/持有者） */
    @TableField("user_id")
    private Long userId;

    /** 当前持有人用户ID（赠送后会变更） */
    @TableField("current_owner_id")
    private Long currentOwnerId;

    /** 卡密账户（如卡号） */
    @TableField("card_account")
    private String cardAccount;

    /** 卡密密码（明码存储，注意实际业务需评估安全性） */
    @TableField("card_password")
    private String cardPassword;

    /** 状态（1=已激活，0=未激活） */
    @TableField("is_activated")
    private Integer isActivated;

    /** 赠送状态：0=未赠送，1=已赠送，2=待支付（锁定中） */
    @TableField("transfer_status")
    private Integer transferStatus;

    /** 赠送给的用户ID */
    @TableField("transfer_to_user_id")
    private Long transferToUserId;

    /** 赠送时间 */
    @TableField("transfer_time")
    private LocalDateTime transferTime;

    /** 锁定该卡密的订单号（微信支付待支付期间） */
    @TableField("lock_order_no")
    private String lockOrderNo;

    /** 锁定过期时间 */
    @TableField("lock_expire_time")
    private LocalDateTime lockExpireTime;

    /** 使用时间 */
    @TableField("used_time")
    private LocalDateTime usedTime;

    /** 卡密过期时间（未使用状态的过期） */
    @TableField("expire_time")
    private LocalDateTime expireTime;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;

    /** 卡密类型：1=会员卡密，2=代理商卡密 */
    @TableField("card_type")
    private Integer cardType;

    /** 代理商套餐ID（card_type=2时指向admin_package_card.id） */
    @TableField("agent_package_id")
    private Long agentPackageId;

    /** 逻辑删除 */
    @TableLogic
    private Integer deleted;
}