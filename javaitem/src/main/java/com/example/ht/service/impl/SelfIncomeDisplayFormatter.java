package com.example.ht.service.impl;

import com.example.ht.entity.TransactionRecord;
import com.example.ht.entity.OrderInfo;
import com.example.ht.payment.entity.PaymentOrder;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;

/** 仅供自营明细展示的文案，不参与账户金额计算。 */
public final class SelfIncomeDisplayFormatter {
    private SelfIncomeDisplayFormatter() {}

    public static String salesDescription(String buyerName, String productName) {
        String buyer = StringUtils.hasText(buyerName) ? buyerName : "买家";
        String product = StringUtils.hasText(productName) ? productName : "商品";
        return "销售单收入-\"" + buyer + "\"购买\"" + product + "\"等商品";
    }

    public static TransactionRecord feeRecord(PaymentOrder payment, OrderInfo order, String buyerName) {
        if (payment == null || order == null || !Integer.valueOf(1).equals(order.getOrderType())
                || (payment.getPayStatus() == null ||
                    (!Integer.valueOf(3).equals(payment.getPayStatus()) && !Integer.valueOf(6).equals(payment.getPayStatus())))
                || payment.getFeeAmount() == null || payment.getFeeAmount().compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        TransactionRecord record = new TransactionRecord();
        record.setRecordType("fee");
        record.setId(payment.getId());
        record.setTransactionNo(payment.getPayOrderNo());
        record.setUserId(order.getSellerId());
        record.setAccountType(1);
        record.setTransactionType(2);
        record.setBusinessType(9);
        record.setAmount(payment.getFeeAmount());
        record.setStatus(1);
        record.setCreateTime(payment.getPayTime() != null ? payment.getPayTime() : payment.getUpdateTime());
        record.setOrderNo(payment.getBizOrderNo());
        String buyer = StringUtils.hasText(buyerName) ? buyerName : "买家";
        String product = StringUtils.hasText(order.getProductName()) ? order.getProductName() : "商品";
        record.setDescription("\"" + buyer + "\"购买\"" + product + "\"等商品的交易手续费");
        return record;
    }

    public static String title(TransactionRecord record) {
        if ("fee".equals(record.getRecordType())) return "交易手续费";
        Integer businessType = record.getBusinessType();
        if (businessType == null) return "其他";
        switch (businessType) {
            case 1:
                if (StringUtils.hasText(record.getRemark())) return record.getRemark();
                return StringUtils.hasText(record.getDescription()) ? record.getDescription() : "商品销售";
            case 2: return "佣金收入";
            case 3: return "账户充值";
            case 4: return "提现到银行卡";
            case 5: return "订单退款";
            default: return "其他";
        }
    }
}
