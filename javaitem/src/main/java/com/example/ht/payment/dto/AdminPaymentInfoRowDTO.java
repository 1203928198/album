package com.example.ht.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 管理端支付信息列表行（需求6：支付信息查看-只读）
 *
 * <p>金额口径：payment_order.payment_amount 在库中为 decimal(15,2)【单位：元】（doc/sql/ht_db.sql，
 * 与 PayServiceImpl.setPaymentAmount(orderInfo.getTotalAmount()) 等写入路径一致，本模块不存在 amount_cent
 * 分字段，无需分转元；此处直接返回 BigDecimal，保留2位小数）。
 *
 * <p>关联口径：orderNo=bizOrderNo（业务订单号，关联 order_info.order_no）；
 * userNickname 取 sys_user.nickname，为空回退 sys_user.username，用户不存在或逻辑删除(deleted=1)时为 null；
 * refundStatus 为该支付单（refund_order.pay_order_no=payment_order.pay_order_no）最近一条退款单的
 * refund_status（1-申请中 2-退款中 3-退款成功 4-退款失败 5-已关闭），无退款记录时为 null；
 * 一笔支付单可能多次部分退款，此处仅取最新一条状态，完整退款列表见详情接口。
 */
@Data
@Schema(description = "管理端支付信息列表行（需求6）")
public class AdminPaymentInfoRowDTO {

    @Schema(description = "支付单主键ID（payment_order.id）", example = "1001")
    private Long paymentId;

    @Schema(description = "支付订单号（payment_order.pay_order_no）", example = "PAY1759291617188e8364cdf")
    private String payOrderNo;

    @Schema(description = "业务订单号（bizOrderNo=payment_order.biz_order_no，关联order_info.order_no）", example = "O17592916165748097")
    private String orderNo;

    @Schema(description = "付款用户ID", example = "94")
    private Long userId;

    @Schema(description = "用户昵称（sys_user.nickname，为空回退username；用户不存在/已逻辑删除时为null）", example = "Boos")
    private String userNickname;

    @Schema(description = "支付渠道（pay_method）：DOUGONG-汇付,PLATFORM_WECHAT-平台微信,WECHAT_MP-直连微信,WECHAT_VIRTUAL_PAY-微信虚拟支付,BALANCE等", example = "WECHAT_MP")
    private String payMethod;

    @Schema(description = "支付状态：1-待支付 2-支付中 3-支付成功 4-支付失败 5-已关闭 6-已退款", example = "3")
    private Integer payStatus;

    @Schema(description = "支付状态文本：待支付/支付中/支付成功/支付失败/已关闭/已退款（未知编码回退为 未知(编码)）", example = "支付成功")
    private String payStatusLabel;

    @Schema(description = "支付金额（元，decimal(15,2)，2位小数）", example = "38.00")
    private BigDecimal paymentAmount;

    @Schema(description = "渠道交易号（channel_trade_no，微信/支付宝原始交易号、汇付回调out_trans_id），可为空", example = "420000123420251001")
    private String channelTradeNo;

    @Schema(description = "第三方支付流水号（third_pay_no），可为空", example = "HF202510011210")
    private String thirdPayNo;

    @Schema(description = "支付完成时间（pay_time），未支付完成时为null", example = "2025-10-01T14:06:57")
    private LocalDateTime payTime;

    @Schema(description = "创建时间（create_time）", example = "2025-10-01T14:06:57")
    private LocalDateTime createTime;

    @Schema(description = "最新退款状态：1-申请中 2-退款中 3-退款成功 4-退款失败 5-已关闭；无退款记录为null", example = "3")
    private Integer refundStatus;

    @Schema(description = "最新退款状态文本：申请中/退款中/退款成功/退款失败/已关闭；无退款记录为null", example = "退款成功")
    private String refundStatusLabel;
}
