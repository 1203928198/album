package com.example.ht.onboard.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import java.util.List;
import java.util.Map;

/**
 * 商户业务开通请求参数
 * 封装汇付商户业务开通接口所需的参数
 */
@Data
@Schema(description = "商户业务开通请求参数")
public class MerchantBusiOpenRequest {

    /**
     * 请求流水号：同一商户号当天唯一
     */
    @JsonProperty("req_seq_id")
    @NotBlank(message = "请求流水号不能为空")
    @Schema(description = "请求流水号，同一商户号当天唯一",
            example = "2022012614120615001",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String reqSeqId;

    /**
     * 请求日期：格式yyyyMMdd
     */
    @JsonProperty("req_date")
    @NotBlank(message = "请求日期不能为空")
    @Schema(description = "请求日期，格式：yyyyMMdd",
            example = "20220904",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String reqDate;

    /**
     * 汇付客户ID
     */
    @JsonProperty("huifu_id")
    @NotBlank(message = "汇付客户ID不能为空")
    @Schema(description = "汇付客户ID",
            example = "6666000104778898",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String huifuId;

    /**
     * 直属渠道号
     */
    @JsonProperty("upper_huifu_id")
    @NotBlank(message = "直属渠道号不能为空")
    @Schema(description = "直属渠道号",
            example = "6666000123123123",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String upperHuifuId;

    /**
     * 微信支付宝商户简称
     */
    @JsonProperty("short_name")
    @Schema(description = "微信支付宝商户简称，企业商户必填",
            example = "上海汇付")
    private String shortName;

    /**
     * 签约人信息
     */
    @JsonProperty("sign_user_info")
    @Schema(description = "签约人信息，jsonObject格式",
            example = "{\"name\":\"张三\",\"cert_type\":\"00\",\"cert_no\":\"310112200001018888\"}")
    private String signUserInfo;

    /**
     * 商户业务类型
     */
    @JsonProperty("mer_bus_type")
    @Schema(description = "商户业务类型，快捷、网银等开通时必填",
            example = "01")
    private String merBusType;

    /**
     * 是否交易手续费外扣
     */
    @JsonProperty("out_fee_flag")
    @Schema(description = "是否交易手续费外扣，1:外扣 2:内扣（默认2内扣）",
            example = "1")
    private String outFeeFlag;

    /**
     * 交易手续费外扣汇付ID
     */
    @JsonProperty("out_fee_huifuid")
    @Schema(description = "交易手续费外扣汇付ID，开通外扣时必填",
            example = "6666000123123123")
    private String outFeeHuifuid;

    /**
     * 交易手续费外扣时的账户类型
     */
    @JsonProperty("out_fee_acct_type")
    @Schema(description = "交易手续费外扣时的账户类型，01-基本户（默认），05-充值户，09-营销户",
            example = "01")
    private String outFeeAcctType;

    /**
     * 支付宝配置对象
     */
    @JsonProperty("ali_conf_list")
    @Schema(description = "支付宝配置对象，jsonArray格式")
    private String aliConfList;

    /**
     * 微信配置对象
     */
    @JsonProperty("wx_conf_list")
    @Schema(description = "微信配置对象，jsonArray格式")
    private String wxConfList;

    /**
     * 银联二维码配置
     */
    @JsonProperty("union_conf_list")
    @Schema(description = "银联二维码配置，jsonArray格式")
    private String unionConfList;

    /**
     * 银行卡业务配置
     */
    @JsonProperty("bank_card_conf")
    @Schema(description = "银行卡业务配置，jsonObject格式")
    private String bankCardConf;

    /**
     * 协议配置
     */
    @JsonProperty("agreement_info")
    @Schema(description = "协议信息，jsonObject格式")
    private String agreementInfo;

    /**
     * 延迟入账开关
     */
    @JsonProperty("delay_flag")
    @Schema(description = "延迟入账开关，Y:是 N:否，默认否", example = "N")
    private String delayFlag;

    /**
     * 强制延迟标记
     */
    @JsonProperty("forced_delay_flag")
    @Schema(description = "强制延迟标记，Y:是 N:否，默认否", example = "N")
    private String forcedDelayFlag;

    /**
     * 是否开通在线退款
     */
    @JsonProperty("online_refund")
    @Schema(description = "是否开通在线退款，Y:是 N:否", example = "Y")
    private String onlineRefund;

    /**
     * 是否支持平台退款
     */
    @JsonProperty("platform_refund")
    @Schema(description = "是否支持平台退款，Y:是 N:否", example = "Y")
    private String platformRefund;

    /**
     * 审核消息异步通知地址
     */
    @JsonProperty("async_return_url")
    @Schema(description = "审核消息异步通知地址", example = "http://example.com/notify")
    private String asyncReturnUrl;

    /**
     * 业务开通结果异步通知地址
     */
    @JsonProperty("busi_async_return_url")
    @Schema(description = "业务开通结果异步通知地址", example = "http://example.com/busi_notify")
    private String busiAsyncReturnUrl;

    /**
     * 分账配置信息
     */
    @JsonProperty("split_conf_info")
    @Schema(description = "分账配置信息，jsonObject格式")
    private String splitConfInfo;

    /**
     * 余额支付配置
     */
    @JsonProperty("balance_pay_config")
    @Schema(description = "余额支付配置，jsonObject格式")
    private String balancePayConfig;

}
