package com.example.ht.dto;

import lombok.Data;

import javax.validation.Valid;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.util.List;

/**
 * 商家开单（代客下单）请求
 */
@Data
public class MerchantBillCreateDTO {

    /** 客户用户 ID；可空表示散客（仅留收货信息） */
    private Long buyerUserId;

    @NotEmpty(message = "商品不能为空")
    @Valid
    private List<Item> items;

    /** 配送：express / pickup */
    private String deliveryType = "express";

    private Long addressId;
    private Long pickupPointId;
    private String pickupContactName;
    private String pickupContactPhone;

    /** 粘贴/自定义收货信息（无 addressId 时使用） */
    private String receiverName;
    private String receiverPhone;
    private String receiverProvince;
    private String receiverCity;
    private String receiverArea;
    private String receiverAddress;

    /** 发货人快照（可选） */
    private String senderName;
    private String senderPhone;

    private String buyerRemark;

    /**
     * 收款状态：UNPAID-未收款 / PRIVATE_PAID-已私下收款 / DEBT-已欠款
     */
    @NotNull(message = "收款状态不能为空")
    private String collectStatus = "UNPAID";

    /** 是否仅存草稿（不落正式订单） */
    private Boolean draft = false;

    @Data
    public static class Item {
        /** 正式商品 ID；为空时按临时商品处理（需 tempName + price） */
        private Long productId;
        private String productSpec;
        @NotNull(message = "数量不能为空")
        private Integer quantity;
        /** 卖家可改价；空则按买家可见价；临时商品必填 */
        private String price;
        /** 临时商品名称（productId 为空时必填，不落商品库） */
        private String tempName;
    }
}
