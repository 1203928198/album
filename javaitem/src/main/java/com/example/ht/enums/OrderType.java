package com.example.ht.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 订单类型枚举类
 */
@Getter
@AllArgsConstructor
public enum OrderType {

    // 商品
    PRODUCT(1, "商品"),
    // 会员
    MEMBERSHIP(2, "会员"),
    // 代理商
    AGENT(3, "代理商"),
    // 卡密购买（会员卡密）
    CARD_PURCHASE(4, "卡密购买"),
    // 代理商卡密购买
    AGENT_CARD_PURCHASE(5, "代理商卡密购买"),
    // 卡密赠送
    CARD_TRANSFER(6, "卡密赠送"),
    // 存储套餐
    STORAGE_PACKAGE(7, "存储套餐"),
    // 赠送购买（购买新卡密直接赠送给下级）
    GIFT_PURCHASE(8, "赠送购买"),
    // 收款码支付
    QR_PAYMENT(9, "收款码支付"),
    // 同步加速
    SYNC_BOOST(10, "同步加速")
    ;

    private final int code;
    private final String name;

}
