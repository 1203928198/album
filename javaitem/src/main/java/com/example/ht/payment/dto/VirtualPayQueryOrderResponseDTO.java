package com.example.ht.payment.dto;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 虚拟支付官方查询订单接口响应
 */
@Data
@Schema(description = "虚拟支付官方查询订单接口响应")
public class VirtualPayQueryOrderResponseDTO {
    @Schema(description = "订单号")
    private String orderId;
    @Schema(description = "创建时间")
    private Long createTime;
    @Schema(description = "更新时间")
    private Long updateTime;
    @Schema(description = "当前状态")
    private Integer status;
    @Schema(description = "业务类型0-短剧")
    private Integer bizType;
    @Schema(description = "订单金额，单位分")
    private Long orderFee;
    @Schema(description = "订单优惠金额，单位分(暂无此字段)")
    private Long couponFee;
    @Schema(description = "用户支付金额")
    private Long paidFee;
    @Schema(description = "订单类型")
    private Integer orderType;
    @Schema(description = "当类型为退款单时表示退款金额，单位分")
    private Long refundFee;
    @Schema(description = "支付/退款时间，unix秒级时间戳")
    private Long paidTime;
    @Schema(description = "发货时间")
    private Long provideTime;
    @Schema(description = "订单创建时传的信息")
    private String bizMeta;
    @Schema(description = "环境类型1-现网 2-沙箱")
    private Integer envType;
    @Schema(description = "下单时米大师返回的token")
    private String token;
    @Schema(description = "支付单类型时表示此单经过退款还剩余的金额，单位分")
    private Long leftFee;
    @Schema(description = "微信内部单号")
    private String wxOrderId;
    @Schema(description = "渠道单号，为用户微信支付详情页面上的商户单号")
    private String channelOrderId;
    @Schema(description = "微信支付交易单号，为用户微信支付详情页面上的交易单号")
    private String wxpayOrderId;
    @Schema(description = "结算时间的秒级时间戳，大于0表示结算成功")
    private Long settTime;
    @Schema(description = "结算状态0-未开始结算 1-结算中 2-结算成功 3-待结算（与0相同）")
    private Integer settState;
    @Schema(description = "虚拟支付技术服务费，单位为分；sett_state = 2时返回")
    private Long platformFeeFen;
    @Schema(description = "公众号、视频号平台的cps服务费，单位为分；sett_state = 2时返回")
    private Long cpsFeeFen;
    @Schema(description = "扩展信息")
    private JsonNode ext;
}
