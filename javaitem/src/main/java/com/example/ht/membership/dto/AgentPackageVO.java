package com.example.ht.membership.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 代理商套餐VO
 * 用于管理端展示代理商套餐信息
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class AgentPackageVO {

    /**
     * 套餐ID
     */
    private Long id;

    /**
     * 套餐名称
     */
    private String packageName;

    /**
     * 套餐价格
     */
    private BigDecimal packagePrice;

    /**
     * 批发折扣率（如0.85表示8.5折）
     */
    private BigDecimal discountRate;

    /**
     * 包含卡密总数
     */
    private Integer cardCount;

    /**
     * 套餐描述
     */
    private String description;

    /**
     * 排序
     */
    private Integer sortOrder;

    /**
     * 状态：0-禁用，1-启用
     */
    private Integer status;

    /**
     * 代理商等级：1=一级代理商，2=二级代理商
     */
    private Integer agentLevel;

    /**
     * 活动价（为NULL时无活动价）
     */
    private BigDecimal activityPrice;

    /**
     * 时长类型：1=天，2=月，3=年
     */
    private Integer durationType;

    /**
     * 时长数值
     */
    private Integer durationValue;

    /**
     * 活动开始时间
     */
    private LocalDateTime activityStartTime;

    /**
     * 活动结束时间
     */
    private LocalDateTime activityEndTime;

    /**
     * 套餐图片URL
     */
    private String packageImage;

    /**
     * 返佣比例（百分比，如10.00=10%）
     */
    private BigDecimal rebateRatio;

    /**
     * 预计返佣金额
     */
    private BigDecimal estimatedRebate;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 包含的卡密配置列表
     */
    private List<AgentCardConfigVO> cardConfigs;
}
