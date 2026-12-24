package com.example.ht.config.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 客服信息展示VO
 */
@Data
public class CustomerServiceVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 客服ID
     */
    private Long id;

    /**
     * 客服类型: QQ/WECHAT/QQ_GROUP
     */
    private String type;

    /**
     * 客服显示名称
     */
    private String name;

    /**
     * 显示值（QQ号/群号/提示文本）
     */
    private String displayValue;

    /**
     * 二维码图片地址
     */
    private String qrCodeUrl;

    /**
     * 二维码Base64编码
     */
    private String qrCodeBase64;

    /**
     * 是否显示二维码
     */
    private Boolean showQrCode;

    /**
     * 快速跳转链接
     */
    private String actionLink;

    /**
     * 操作按钮文本
     */
    private String actionText;

    /**
     * 显示顺序
     */
    private Integer displayOrder;
}