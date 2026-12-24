package com.example.ht.membership.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import javax.validation.Valid;
import javax.validation.constraints.DecimalMax;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 代理商套餐创建DTO
 * 用于创建代理商套餐的请求参数
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class AgentPackageCreateDTO {

    /**
     * 套餐名称
     */
    @NotBlank(message = "套餐名称不能为空")
    private String packageName;

    /**
     * 套餐价格
     */
    @NotNull(message = "套餐价格不能为空")
    @DecimalMin(value = "0.01", message = "套餐价格必须大于0")
    private BigDecimal packagePrice;

    /**
     * 批发折扣率（如0.85表示8.5折）
     */
    @NotNull(message = "批发折扣不能为空")
    @DecimalMin(value = "0.01", message = "批发折扣必须大于0")
    @DecimalMax(value = "1.00", message = "批发折扣不能大于1")
    private BigDecimal discountRate;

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
    @DecimalMin(value = "0.01", message = "活动价必须大于0")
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
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime activityStartTime;

    /**
     * 活动结束时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime activityEndTime;

    /**
     * 套餐图片URL
     */
    private String packageImage;

    /**
     * 返佣比例（百分比，如10.00=10%）
     */
    @DecimalMin(value = "0", message = "返佣比例不能小于0")
    @DecimalMax(value = "100", message = "返佣比例不能大于100")
    private BigDecimal rebateRatio;

    /**
     * 预计返佣金额
     */
    private BigDecimal estimatedRebate;

    /**
     * 包含的卡密配置列表
     */
    @Valid
    private List<CardConfigDTO> cardConfigs;
}
