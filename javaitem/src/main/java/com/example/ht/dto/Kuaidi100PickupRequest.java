package com.example.ht.dto;

import lombok.Data;

/**
 * 快递100 上门取件 / 退货取件请求
 */
@Data
public class Kuaidi100PickupRequest {

    /** 关联订单号（可选，用于回填） */
    private String orderNo;

    /** 快递公司编码，如 zhongtong */
    private String company;

    /** 寄件人姓名 */
    private String sendName;

    /** 寄件人手机 */
    private String sendMobile;

    /** 寄件省 */
    private String sendProvince;

    /** 寄件市 */
    private String sendCity;

    /** 寄件区 */
    private String sendArea;

    /** 寄件详细地址 */
    private String sendAddress;

    /** 收件人姓名 */
    private String recName;

    /** 收件人手机 */
    private String recMobile;

    /** 收件省 */
    private String recProvince;

    /** 收件市 */
    private String recCity;

    /** 收件区 */
    private String recArea;

    /** 收件详细地址 */
    private String recAddress;

    /** 物品名称 */
    private String cargo = "商品";

    /** 预约取件时间，如 2026-10-23 14:00:00 */
    private String pickupTime;

    /** 备注 */
    private String remark;

    /** 场景：pickup-上门寄件 / return-退货取件 */
    private String scene = "pickup";
}
