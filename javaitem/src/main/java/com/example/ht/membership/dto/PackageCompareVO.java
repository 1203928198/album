package com.example.ht.membership.dto;

import lombok.Data;

import java.util.List;

/**
 * 套餐对比VO（小程序端使用）
 * 用于权益拦截界面展示套餐对比数据
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class PackageCompareVO {

    /**
     * 所有权益定义列表
     */
    private List<BenefitCompareItem> allBenefits;

    /**
     * 所有套餐列表（包含各套餐对应权益的启用状态）
     */
    private List<PackageCompareItem> packages;

    /**
     * 权益对比项
     */
    @Data
    public static class BenefitCompareItem {
        /**
         * 权益ID
         */
        private Long benefitId;

        /**
         * 权益名称
         */
        private String benefitName;

        /**
         * 权益图标
         */
        private String benefitIcon;

        /**
         * 权益描述
         */
        private String benefitDesc;
    }

    /**
     * 套餐对比项
     */
    @Data
    public static class PackageCompareItem {
        /**
         * 套餐ID
         */
        private Long packageId;

        /**
         * 套餐名称
         */
        private String packageName;

        /**
         * 套餐价格
         */
        private java.math.BigDecimal price;

        /**
         * 有效期（天）
         */
        private Integer validDays;

        /**
         * 空间大小
         */
        private String storageSize;

        /**
         * 套餐包含的权益（权益ID -> 权益值）
         */
        private List<PackageBenefitCompareItem> benefits;
    }

    /**
     * 套餐权益对比项
     */
    @Data
    public static class PackageBenefitCompareItem {
        /**
         * 权益ID
         */
        private Long benefitId;

        /**
         * 是否包含该权益
         */
        private Boolean included;

        /**
         * 权益值（如空间大小：300G/1T/无限）
         */
        private String benefitValue;
    }
}
