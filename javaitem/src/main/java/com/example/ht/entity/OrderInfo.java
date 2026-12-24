package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单实体类
 *
 * @author ht
 * @since 2024-01-01
 */
@Data
@TableName("order_info")
public class OrderInfo {

    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 订单类型 1.商品 2.会员 3.代理商
     * 1.商品订单 2.会员订单 3.代理商订单
     */
    @TableField("order_type")
    private Integer orderType = 1;

    /**
     * 订单号
     */
    @TableField("order_no")
    private String orderNo;

    /**
     * 买家用户ID
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 卖家用户ID
     */
    @TableField("seller_id")
    private Long sellerId;

    /**
     * 商品ID
     */
    @TableField("product_id")
    private Long productId;

    /**
     * 商品名称
     */
    @TableField("product_name")
    private String productName;

    /**
     * 商品图片
     */
    @TableField("product_image")
    private String productImage;

    /**
     * 商品规格
     */
    @TableField("product_spec")
    private String productSpec;

    /**
     * 购买数量
     */
    @TableField("quantity")
    private Integer quantity;

    /**
     * 单价
     */
    @TableField("unit_price")
    private BigDecimal unitPrice;

    /**
     * 运费
     */
    @TableField("shipping_fee")
    private BigDecimal shippingFee;

    /**
     * 总金额
     */
    @TableField("total_amount")
    private BigDecimal totalAmount;

    /**
     * 订单状态：0-待付款，1-待发货，2-待收货，3-已完成，4-已取消，5-退款中，6-已退款
     */
    @TableField("order_status")
    private Integer orderStatus;

    /**
     * 支付状态：0-未支付，1-已支付，2-部分退款，3-全额退款
     */
    @TableField("pay_status")
    private Integer payStatus;

    /**
     * 已退款金额（累计）
     */
    @TableField("refund_amount")
    private BigDecimal refundAmount;

    /**
     * 退款完成时间
     */
    @TableField("refund_time")
    private LocalDateTime refundTime;

    /**
     * 支付方式：WECHAT_MP（微信小程序），ALIPAY_MP（支付宝），BALANCE（余额）等
     */
    @TableField("pay_method")
    private String payMethod;

    /**
     * 支付订单号
     */
    @TableField("pay_order_no")
    private String payOrderNo;

    /**
     * 支付时间
     */
    @TableField("pay_time")
    private LocalDateTime payTime;

    /**
     * 发货时间
     */
    @TableField("ship_time")
    private LocalDateTime shipTime;

    /**
     * 收货时间
     */
    @TableField("receive_time")
    private LocalDateTime receiveTime;

    /**
     * 取消时间
     */
    @TableField("cancel_time")
    private LocalDateTime cancelTime;

    /**
     * 取消原因
     */
    @TableField("cancel_reason")
    private String cancelReason;

    /**
     * 收货地址ID
     */
    @TableField("address_id")
    private Long addressId;

    /**
     * 配送方式：express-快递/pickup-自提
     */
    @TableField("delivery_type")
    private String deliveryType;

    /**
     * 提货点ID快照
     */
    @TableField("pickup_point_id")
    private Long pickupPointId;

    /**
     * 提货点名称快照
     */
    @TableField("pickup_point_name")
    private String pickupPointName;

    /**
     * 提货点地址快照
     */
    @TableField("pickup_point_address")
    private String pickupPointAddress;

    /**
     * 提货点电话快照
     */
    @TableField("pickup_point_phone")
    private String pickupPointPhone;

    /**
     * 仓库名称快照
     */
    @TableField("pickup_warehouse_name")
    private String pickupWarehouseName;

    /**
     * 自提客户姓名
     */
    @TableField("pickup_contact_name")
    private String pickupContactName;

    /**
     * 自提客户手机号
     */
    @TableField("pickup_contact_phone")
    private String pickupContactPhone;

    /**
     * 自提核销码快照
     */
    @TableField("pickup_verify_code")
    private String pickupVerifyCode;

    /**
     * 是否已核销：0-否，1-是
     */
    @TableField("pickup_verified")
    private Integer pickupVerified;

    /**
     * 核销时间
     */
    @TableField("pickup_verify_time")
    private LocalDateTime pickupVerifyTime;

    /**
     * 提货点纬度快照
     */
    @TableField("pickup_latitude")
    private java.math.BigDecimal pickupLatitude;

    /**
     * 提货点经度快照
     */
    @TableField("pickup_longitude")
    private java.math.BigDecimal pickupLongitude;

    /**
     * 收货人信息，JSON格式
     */
    @TableField("receiver_info")
    private String receiverInfo;

    /**
     * 是否需要买家实名信息：0-否，1-是
     */
    @TableField("identity_required")
    private Integer identityRequired;

    /**
     * 买家清关实名姓名
     */
    @TableField("buyer_real_name")
    private String buyerRealName;

    /**
     * 买家身份证号（AES-GCM 密文）
     */
    @TableField("buyer_id_card_ciphertext")
    private String buyerIdCardCiphertext;

    /**
     * 订单备注
     */
    @TableField("remark")
    private String remark;

    /**
     * 物流公司（单包裹）
     */
    @TableField("logistics_company")
    private String logisticsCompany;

    /**
     * 运单号（单包裹）
     */
    @TableField("tracking_no")
    private String trackingNo;

    /**
     * 微信物流查询token
     */
    @TableField("waybill_token")
    private String waybillToken;

    /**
     * 微信运力公司编码，如 SF、ZTO
     */
    @TableField("delivery_id")
    private String deliveryId;

    /**
     * 物流状态：0-未知,1-已揽件,2-运输中,3-派件中,4-已签收,5-异常,6-代签收
     */
    @TableField("logistics_status")
    private Integer logisticsStatus;

    /**
     * 微信支付交易单号
     */
    @TableField("transaction_id")
    private String transactionId;

    /**
     * 创建时间
     */
    @TableField("create_time")
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @TableField("update_time")
    private LocalDateTime updateTime;

    /**
     * 逻辑删除标记：0-未删除，1-已删除
     */
    @TableField("deleted")
    private Integer deleted;

    /**
     * 乐观锁版本号（暂未在数据库中实现）
     */
    @TableField(exist = false)
    private Integer version;

}
