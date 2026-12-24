package com.example.ht.membership.util;

import com.example.ht.common.ErrorCode;
import com.example.ht.exception.BusinessException;
import com.example.ht.newdata.entity.AdminPackageCard;

import java.math.BigDecimal;

/**
 * 代理商套餐定价工具
 * 统一以 activityPrice 为准，忽略活动时间。
 */
public final class AgentPriceUtil {

    private AgentPriceUtil() {}

    /**
     * 获取活动价，若未配置则抛错（用于真实交易）
     */
    public static BigDecimal requireActivityPrice(AdminPackageCard pkg, String action) {
        if (pkg == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "代理商套餐不存在");
        }
        BigDecimal price = pkg.getActivityPrice();
        if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
            String prefix = (action == null || action.isEmpty()) ? "" : action + "：";
            throw new BusinessException(ErrorCode.BAD_REQUEST, prefix + "售价未配置");
        }
        return price;
    }

    /**
     * 获取活动价，未配置返回0（用于展示或估算）
     */
    public static BigDecimal activityPriceOrZero(AdminPackageCard pkg) {
        if (pkg == null) return BigDecimal.ZERO;
        BigDecimal price = pkg.getActivityPrice();
        return (price == null || price.compareTo(BigDecimal.ZERO) <= 0) ? BigDecimal.ZERO : price;
    }
}
