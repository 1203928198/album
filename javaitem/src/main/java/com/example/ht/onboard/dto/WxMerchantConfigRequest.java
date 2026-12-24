package com.example.ht.onboard.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 微信商户配置请求参数
 * 用于配置微信公众号和小程序支付的APPID和授权目录
 * 对应汇付接口：/v2/merchant/busi/config
 *
 * @author Claude
 * @date 2026-01-30
 */
@Data
@Schema(description = "微信商户配置请求参数")
public class WxMerchantConfigRequest {

    /**
     * 汇付客户ID（子商户ID）
     */
    @JsonProperty("huifu_id")
    @NotBlank(message = "汇付客户ID不能为空")
    @Schema(description = "汇付客户ID（子商户ID）",
            example = "6666000123123123",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String huifuId;

    /**
     * 业务开通类型
     * 01-公众号支付
     * 02-小程序支付
     * 03-公众号+小程序
     */
    @JsonProperty("fee_type")
    @NotBlank(message = "业务开通类型不能为空")
    @Schema(description = "业务开通类型：01-公众号支付，02-小程序支付，03-公众号+小程序",
            example = "02",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String feeType;

    /**
     * 公众号支付Appid
     */
    @JsonProperty("wx_woa_app_id")
    @Schema(description = "公众号支付Appid",
            example = "wx3767c5bd01df5061")
    private String wxWoaAppId;

    /**
     * 微信公众号授权目录
     */
    @JsonProperty("wx_woa_path")
    @Schema(description = "微信公众号授权目录",
            example = "https://paas.huifu.com/shouyintai/demo/h5/")
    private String wxWoaPath;

    /**
     * 微信公众号APPID对应的秘钥
     */
    @JsonProperty("wx_woa_secret")
    @Schema(description = "微信公众号APPID对应的秘钥")
    private String wxWoaSecret;

    /**
     * 微信小程序APPID
     */
    @JsonProperty("wx_applet_app_id")
    @Schema(description = "微信小程序APPID",
            example = "wx8523175fea790f10")
    private String wxAppletAppId;

    /**
     * 微信小程序APPID对应的秘钥
     */
    @JsonProperty("wx_applet_secret")
    @Schema(description = "微信小程序APPID对应的秘钥")
    private String wxAppletSecret;

    /**
     * 微信反扫类交易APPID
     * 如需在汇付反扫交易支付完成后获取sub_openid则此参数必传
     */
    @JsonProperty("micro_sub_appid")
    @Schema(description = "微信反扫类交易APPID")
    private String microSubAppid;

    /**
     * 渠道号
     */
    @JsonProperty("bank_channel_no")
    @Schema(description = "渠道号，有值时设置指定值，为空时使用的微信入驻记录",
            example = "JQF00001")
    private String bankChannelNo;

    /**
     * 异步消息接收地址
     */
    @JsonProperty("async_return_url")
    @Schema(description = "异步消息接收地址，为空不推送审核消息",
            example = "http://service.example.com/to/path")
    private String asyncReturnUrl;
}
