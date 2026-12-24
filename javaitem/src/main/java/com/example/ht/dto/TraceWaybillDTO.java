package com.example.ht.dto;

import lombok.Data;

import java.util.List;

/**
 * 传运单请求DTO
 * 用于调用微信 trace_waybill 接口
 */
@Data
public class TraceWaybillDTO {

    /**
     * 订单号（内部使用，不传给微信）
     */
    private String orderNo;

    /**
     * 用户openid（必填）
     */
    private String openid;

    /**
     * 运单号（必填）
     */
    private String waybillId;

    /**
     * 运力公司编码（必填），如 SF、ZTO
     */
    private String deliveryId;

    /**
     * 收件人手机号后4位（必填）
     */
    private String receiverPhone;

    /**
     * 寄件人手机号后4位（可选）
     */
    private String senderPhone;

    /**
     * 微信支付交易单号（必填）
     */
    private String transId;

    /**
     * 订单详情页路径（可选）
     */
    private String orderDetailPath;

    /**
     * 商品信息（可选）
     */
    private List<GoodsInfo> goodsInfo;

    /**
     * 商品信息内部类
     */
    @Data
    public static class GoodsInfo {
        /**
         * 商品名称
         */
        private String goodsName;

        /**
         * 商品图片URL
         */
        private String goodsImgUrl;
    }
}
