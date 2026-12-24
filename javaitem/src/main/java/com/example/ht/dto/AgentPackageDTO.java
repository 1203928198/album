package com.example.ht.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 代理商套餐DTO
 *
 * @author ht
 * @since 2025-01-01
 */
@Data
public class AgentPackageDTO {

    private Long id;

    /**
     * 套餐名称
     */
    @NotBlank(message = "套餐名称不能为空")
    private String name;

    /**
     * 套餐价格
     */
    @NotNull(message = "套餐价格不能为空")
    private BigDecimal price;

    /**
     * 批发折扣（0-1之间的小数，0.9表示9折）
     */
    private BigDecimal discount;

    /**
     * 包含的会员套餐ID列表
     */
    private List<Long> membershipIds;

    /**
     * 会员套餐对应的卡密数量
     * key: membershipId, value: 卡密数量
     */
    private Map<String, Integer> membershipCards;

    /**
     * 套餐描述
     */
    private String description;

    /**
     * 状态：0=禁用，1=启用
     */
    @NotNull(message = "状态不能为空")
    private Integer status;

    /**
     * 创建时间（用于展示）
     */
    private String createTime;

    /**
     * 更新时间（用于展示）
     */
    private String updateTime;
}
