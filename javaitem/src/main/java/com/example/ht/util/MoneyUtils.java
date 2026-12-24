package com.example.ht.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;

/**
 * 金额处理工具类
 * 数据库中以分为单位存储，避免浮点数精度问题
 * 
 * @author ht
 * @since 2024-01-01
 */
public class MoneyUtils {

    /**
     * 人民币分转换为元的倍数
     */
    private static final BigDecimal CENT_TO_YUAN = new BigDecimal("100");

    /**
     * 金额格式化器（保留2位小数）
     */
    private static final DecimalFormat AMOUNT_FORMATTER = new DecimalFormat("#,##0.00");

    /**
     * 金额格式化器（不显示小数位，用于整数金额）
     */
    private static final DecimalFormat INTEGER_AMOUNT_FORMATTER = new DecimalFormat("#,##0");

    /**
     * 将元转换为分（数据库存储）
     * 
     * @param yuan 元金额
     * @return 分金额
     */
    public static Long yuanToCent(BigDecimal yuan) {
        if (yuan == null) {
            return 0L;
        }
        return yuan.multiply(CENT_TO_YUAN).setScale(0, RoundingMode.HALF_UP).longValue();
    }

    /**
     * 将元转换为分（字符串输入）
     * 
     * @param yuanStr 元金额字符串
     * @return 分金额
     */
    public static Long yuanToCent(String yuanStr) {
        if (yuanStr == null || yuanStr.trim().isEmpty()) {
            return 0L;
        }
        try {
            BigDecimal yuan = new BigDecimal(yuanStr);
            return yuanToCent(yuan);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("无效的金额格式: " + yuanStr, e);
        }
    }

    /**
     * 将分转换为元（页面显示）
     * 
     * @param cent 分金额
     * @return 元金额
     */
    public static BigDecimal centToYuan(Long cent) {
        if (cent == null) {
            return BigDecimal.ZERO;
        }
        return new BigDecimal(cent).divide(CENT_TO_YUAN, 2, RoundingMode.HALF_UP);
    }

    /**
     * 将分转换为元字符串（格式化显示）
     * 
     * @param cent 分金额
     * @return 格式化的元金额字符串
     */
    public static String centToYuanString(Long cent) {
        BigDecimal yuan = centToYuan(cent);
        return AMOUNT_FORMATTER.format(yuan);
    }

    /**
     * 将分转换为元字符串（不含千分位符号）
     * 
     * @param cent 分金额
     * @return 元金额字符串
     */
    public static String centToYuanPlain(Long cent) {
        BigDecimal yuan = centToYuan(cent);
        return yuan.toPlainString();
    }

    /**
     * 格式化金额显示（自动选择格式）
     * 
     * @param cent 分金额
     * @param showSign 是否显示正负号
     * @return 格式化的金额字符串
     */
    public static String formatAmount(Long cent, boolean showSign) {
        if (cent == null) {
            return "0.00";
        }

        BigDecimal yuan = centToYuan(cent);
        String formatted;

        // 如果是整数金额，不显示小数位
        if (yuan.remainder(BigDecimal.ONE).compareTo(BigDecimal.ZERO) == 0) {
            formatted = INTEGER_AMOUNT_FORMATTER.format(yuan);
        } else {
            formatted = AMOUNT_FORMATTER.format(yuan);
        }

        if (showSign && cent > 0) {
            return "+" + formatted;
        } else if (showSign && cent < 0) {
            return formatted; // 负号已经包含在格式化结果中
        }

        return formatted;
    }

    /**
     * 格式化金额显示（带单位）
     * 
     * @param cent 分金额
     * @param unit 单位（如："元", "￥"）
     * @return 格式化的金额字符串
     */
    public static String formatAmountWithUnit(Long cent, String unit) {
        String formatted = formatAmount(cent, false);
        return formatted + unit;
    }

    /**
     * 验证金额是否有效
     * 
     * @param yuan 元金额
     * @return 是否有效
     */
    public static boolean isValidAmount(BigDecimal yuan) {
        if (yuan == null) {
            return false;
        }
        // 金额不能为负数且不能超过最大限制（比如100万元）
        return yuan.compareTo(BigDecimal.ZERO) >= 0 && yuan.compareTo(new BigDecimal("1000000")) <= 0;
    }

    /**
     * 验证金额是否有效（字符串输入）
     * 
     * @param yuanStr 元金额字符串
     * @return 是否有效
     */
    public static boolean isValidAmount(String yuanStr) {
        try {
            BigDecimal yuan = new BigDecimal(yuanStr);
            return isValidAmount(yuan);
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * 计算百分比
     * 
     * @param part 部分金额（分）
     * @param total 总金额（分）
     * @return 百分比字符串
     */
    public static String calculatePercentage(Long part, Long total) {
        if (total == null || total == 0 || part == null) {
            return "0.0%";
        }

        BigDecimal partDecimal = new BigDecimal(part);
        BigDecimal totalDecimal = new BigDecimal(total);
        BigDecimal percentage = partDecimal.divide(totalDecimal, 4, RoundingMode.HALF_UP)
                                          .multiply(new BigDecimal("100"));

        return String.format("%.1f%%", percentage);
    }

    /**
     * 金额运算：加法
     * 
     * @param amount1 金额1（分）
     * @param amount2 金额2（分）
     * @return 相加结果（分）
     */
    public static Long add(Long amount1, Long amount2) {
        long a1 = amount1 != null ? amount1 : 0L;
        long a2 = amount2 != null ? amount2 : 0L;
        return a1 + a2;
    }

    /**
     * 金额运算：减法
     * 
     * @param amount1 金额1（分）
     * @param amount2 金额2（分）
     * @return 相减结果（分）
     */
    public static Long subtract(Long amount1, Long amount2) {
        long a1 = amount1 != null ? amount1 : 0L;
        long a2 = amount2 != null ? amount2 : 0L;
        return a1 - a2;
    }

    /**
     * 金额比较
     * 
     * @param amount1 金额1（分）
     * @param amount2 金额2（分）
     * @return 比较结果：-1表示小于，0表示等于，1表示大于
     */
    public static int compare(Long amount1, Long amount2) {
        long a1 = amount1 != null ? amount1 : 0L;
        long a2 = amount2 != null ? amount2 : 0L;
        return Long.compare(a1, a2);
    }

    /**
     * 计算手续费
     * 
     * @param amount 金额（分）
     * @param feeRate 手续费率（如0.006表示0.6%）
     * @param minFee 最小手续费（分）
     * @param maxFee 最大手续费（分）
     * @return 手续费（分）
     */
    public static Long calculateFee(Long amount, BigDecimal feeRate, Long minFee, Long maxFee) {
        if (amount == null || amount <= 0) {
            return 0L;
        }

        // 计算手续费
        BigDecimal amountDecimal = new BigDecimal(amount);
        BigDecimal feeDecimal = amountDecimal.multiply(feeRate);
        Long fee = feeDecimal.setScale(0, RoundingMode.HALF_UP).longValue();

        // 应用最小和最大手续费限制
        if (minFee != null && fee < minFee) {
            fee = minFee;
        }
        if (maxFee != null && fee > maxFee) {
            fee = maxFee;
        }

        return fee;
    }
}