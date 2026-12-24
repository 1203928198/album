package com.example.ht.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 代理商卡密DTO
 *
 * @author ht
 * @since 2025-12-02
 */
@Data
public class AgentCardDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 卡密ID
     */
    private Long id;

    /**
     * 代理商用户ID
     */
    private Long userId;

    /**
     * 会员套餐ID
     */
    private Long cardPackageId;

    /**
     * 套餐名称
     */
    private String packageName;

    /**
     * 卡密号
     */
    private String cardNo;

    /**
     * 卡密密码
     */
    private String cardPassword;

    /**
     * 来源类型：1=购买套餐赠送，2=批量购买
     */
    private Integer sourceType;

    /**
     * 来源类型文本
     */
    private String sourceTypeText;

    /**
     * 来源订单号
     */
    private String sourceOrderNo;

    /**
     * 状态：0=未使用，1=已使用，2=已赠送，3=已过期
     */
    private Integer status;

    /**
     * 状态文本
     */
    private String statusText;

    /**
     * 批发折扣价
     */
    private BigDecimal discountPrice;

    /**
     * 原价
     */
    private BigDecimal originalPrice;

    /**
     * 使用者用户ID
     */
    private Long usedByUserId;

    /**
     * 使用者昵称
     */
    private String usedByUserName;

    /**
     * 使用时间
     */
    private LocalDateTime usedTime;

    /**
     * 过期时间
     */
    private LocalDateTime expireTime;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
}
