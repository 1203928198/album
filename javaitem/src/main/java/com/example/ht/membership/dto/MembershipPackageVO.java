package com.example.ht.membership.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 会员套餐VO（小程序端使用）
 * 包含套餐基本信息和权益列表
 *
 * @author BlackJack
 * @date 2026-01-12
 * @update BlackJack 2026-01-12 增加durationText字段用于显示时长文本
 * @update BlackJack 2026-01-15 增加level字段用于等级校验
 */
@Data
public class MembershipPackageVO {

    /**
     * 套餐ID
     */
    private Long id;

    /**
     * 套餐名称
     */
    private String packageName;

    /**
     * 套餐等级，数字越大等级越高
     */
    private Integer level;

    /**
     * 套餐价格
     */
    private BigDecimal price;

    /**
     * 原价（划线价）
     */
    private BigDecimal originalPrice;

    /**
     * 有效期（天）
     */
    private Integer validDays;

    /**
     * 空间大小
     */
    private String storageSize;

    /**
     * 空间单位（G/T）
     */
    private String unit;

    /**
     * 时长类型：1-周(7天)，2-月(30天)，3-季(90天)，4-半年(180天)，5-年(365天)，6-2年(730天)，7-3年(1095天)
     */
    private Integer durationType;

    /**
     * 时长显示文本（如：周、月、季、半年、年、2年、3年）
     */
    private String durationText;

    /**
     * 套餐描述
     */
    private String description;

    /**
     * 套餐包含的权益列表
     */
    private List<PackageBenefitVO> benefits;
}
