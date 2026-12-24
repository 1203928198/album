package com.example.ht.dto.merchant;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.*;
import java.io.Serializable;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 商户进件请求公共父类
 * 抽取个体商户与企业商户的共同字段，统一基础校验规则
 */
@Data
@Schema(description = "商户进件请求公共参数")
public abstract class BaseMerchantRegistrationRequest implements Serializable {

    // Java 8兼容：不使用@Serial注解（该注解是Java 14+特性）
    private static final long serialVersionUID = 1L;

    // ============================= 基础公共字段 =============================
    /**
     * 请求流水号：同一商户号当天唯一
     */
    @JsonProperty("req_seq_id")
    @NotBlank(message = "请求流水号不能为空")
    @Size(max = 32, message = "请求流水号长度不能超过32字符")
    @Schema(description = "请求流水号，同一商户号当天唯一",
            example = "2022012614120615001",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String reqSeqId;

    /**
     * 请求日期：格式yyyyMMdd（北京时间）
     */
    @JsonProperty("req_date")
    @NotBlank(message = "请求日期不能为空")
    @Pattern(regexp = "^\\d{8}$", message = "请求日期格式错误，应为yyyyMMdd")
    @Schema(description = "请求日期，格式：yyyyMMdd（北京时间）",
            example = "20220125",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String reqDate;

    /**
     * 直属渠道号：商户进件后隶属的渠道商号
     * 后端固定提交，不需要前端传
     */
    @JsonProperty("upper_huifu_id")
//    @NotBlank(message = "直属渠道号不能为空")
//    @Size(max = 18, message = "直属渠道号长度不能超过18字符")
    @Schema(description = "直属渠道号，商户进件后隶属的渠道商号",
            example = "6666000123123123",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String upperHuifuId;

    /**
     * 商户名：个体为负责人姓名，企业为营业执照名称
     */
    @JsonProperty("reg_name")
    @NotBlank(message = "商户名不能为空")
    @Size(max = 64, message = "商户名长度不能超过64字符（个体最大32字符，企业最大64字符）")
    @Schema(description = "商户名：个体商户为负责人姓名，企业商户为营业执照名称",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String regName;

    /**
     * 所属行业：参考汇付MCC编码
     */
    @JsonProperty("mcc")
    @NotBlank(message = "所属行业不能为空（企业商户若use_head_info_flag=Y可省略）")
    @Size(max = 7, message = "MCC编码长度不能超过7字符")
    @Schema(description = "所属行业，参考汇付MCC编码（企业商户若use_head_info_flag=Y可省略）",
            example = "5311",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String mcc = "H5311L";

    /**
     * 场景类型：ONLINE=线上，OFFLINE=线下，ALL=线上线下
     */
    @JsonProperty("scene_type")
    @NotBlank(message = "场景类型不能为空")
    @Pattern(regexp = "^(ONLINE|OFFLINE|ALL)$", message = "场景类型必须为ONLINE、OFFLINE或ALL")
    @Schema(description = "场景类型：ONLINE=线上场景，OFFLINE=线下场景，ALL=线上线下",
            example = "ALL",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String sceneType;

    // ============================= 经营地址公共字段 =============================
    /**
     * 经营省：参考地区码
     */
    @JsonProperty("prov_id")
    @Size(max = 6, message = "经营省编码长度不能超过6字符")
    @Schema(description = "经营省，参考地区码",
            example = "310000")
    private String provId;

    /**
     * 经营市：参考地区码
     */
    @JsonProperty("area_id")
    @Size(max = 6, message = "经营市编码长度不能超过6字符")
    @Schema(description = "经营市，参考地区码",
            example = "310100")
    private String areaId;

    /**
     * 经营区：参考地区码（必填）
     */
    @JsonProperty("district_id")
    @NotBlank(message = "经营区不能为空")
    @Size(max = 6, message = "经营区编码长度不能超过6字符")
    @Schema(description = "经营区，参考地区码",
            example = "310101",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String districtId;

    /**
     * 经营详细地址：场景含线下时必填
     */
    @JsonProperty("detail_addr")
    @Size(max = 256, message = "经营详细地址长度不能超过256字符")
    @Schema(description = "经营详细地址，scene_type含OFFLINE/ALL时必填",
            example = "上海市徐汇区XX路XX号")
    private String detailAddr;

    // ============================= 法人/负责人公共字段 =============================
    /**
     * 法人/负责人证件号码：个体只支持身份证，年龄18-80岁
     */
    @JsonProperty("legal_cert_no")
    @NotBlank(message = "法人/负责人证件号码不能为空（企业商户若use_head_info_flag=Y可省略）")
    @Size(max = 32, message = "证件号码长度不能超过32字符")
    @Pattern(regexp = "^[1-9]\\d{5}(18|19|20)\\d{2}((0[1-9])|(1[0-2]))(([0-2][1-9])|10|20|30|31)\\d{3}[0-9Xx]$",
            message = "身份证号码格式错误（个体仅支持身份证）")
    @Schema(description = "法人/负责人证件号码：个体只支持身份证，年龄18-80岁（企业商户若use_head_info_flag=Y可省略）",
            example = "310112200001018888",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String legalCertNo;

    /**
     * 法人/负责人证件有效期开始日期：格式yyyyMMdd，需小于当前日期
     */
    @JsonProperty("legal_cert_begin_date")
    @NotBlank(message = "法人/负责人证件有效期开始日期不能为空（企业商户若use_head_info_flag=Y可省略）")
    @Pattern(regexp = "^\\d{8}$", message = "证件开始日期格式错误，应为yyyyMMdd")
    @Schema(description = "法人/负责人证件有效期开始日期，格式：yyyyMMdd（需小于当前日期）（企业商户若use_head_info_flag=Y可省略）",
            example = "20110112",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String legalCertBeginDate;

    /**
     * 法人/负责人证件有效期类型：1=长期有效，0=非长期有效
     */
    @JsonProperty("legal_cert_validity_type")
    @Pattern(regexp = "^[01]$", message = "证件有效期类型必须为0（非长期）或1（长期）")
    @Schema(description = "法人/负责人证件有效期类型：1=长期有效，0=非长期有效",
            example = "1",
            defaultValue = "0")
    private String legalCertValidityType;

    /**
     * 法人/负责人证件有效期截止日期：格式yyyyMMdd，需大于当前日期（非长期时必填）
     */
    @JsonProperty("legal_cert_end_date")
//    @NotBlank(message = "法人/负责人证件有效期截止日期不能为空（长期有效时可空）（企业商户若use_head_info_flag=Y可省略）")
//    @Pattern(regexp = "^\\d{8}$", message = "证件截止日期格式错误，应为yyyyMMdd")
    @Schema(description = "法人/负责人证件有效期截止日期，格式：yyyyMMdd（需大于当前日期；legal_cert_validity_type=0时必填，=1时可空）（企业商户若use_head_info_flag=Y可省略）",
            example = "20410112",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String legalCertEndDate;

    /**
     * 法人/负责人证件地址
     */
    @JsonProperty("legal_addr")
    @NotBlank(message = "法人/负责人证件地址不能为空")
    @Size(max = 256, message = "证件地址长度不能超过256字符")
    @Schema(description = "法人/负责人证件地址",
            example = "上海市徐汇区XX路XX号",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String legalAddr;

    /**
     * 法人/负责人身份证国徽面：个体F41，企业F03
     */
    @JsonProperty("legal_cert_back_pic")
    @NotBlank(message = "法人/负责人身份证国徽面不能为空")
//    @Size(max = 64, message = "国徽面图片标识长度不能超过64字符")
    @Schema(description = "法人/负责人身份证国徽面（文件类型：个体F41，企业F03）",
            example = "57cc7f00-600a-33ab-b614-6221bbf2e530",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String legalCertBackPic;

    /**
     * 法人/负责人身份证人像面：个体F40，企业F02
     */
    @JsonProperty("legal_cert_front_pic")
    @NotBlank(message = "法人/负责人身份证人像面不能为空")
//    @Size(max = 64, message = "人像面图片标识长度不能超过64字符")
    @Schema(description = "法人/负责人身份证人像面（文件类型：个体F40，企业F02）",
            example = "57cc7f00-600a-33ab-b614-6221bbf2e530",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String legalCertFrontPic;

    // ============================= 联系人公共字段 =============================
    /**
     * 联系人手机号：11位数字（企业必填，个体与legal_mobile_no复用）
     */
    @JsonProperty("contact_mobile_no")
    @NotBlank(message = "联系人手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式错误，需为11位数字")
    @Schema(description = "联系人手机号，需为11位数字",
            example = "18611111111",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String contactMobileNo;

    /**
     * 联系人电子邮箱：需含@
     */
    @JsonProperty("contact_email")
    @NotBlank(message = "联系人电子邮箱不能为空")
    @Email(message = "电子邮箱格式错误，需含@")
    @Size(max = 32, message = "电子邮箱长度不能超过32字符")
    @Schema(description = "联系人电子邮箱，需遵循邮箱格式（含@）",
            example = "huifu@xxx.com",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String contactEmail;

    // ============================= 结算/取现公共字段 =============================
    /**
     * 结算卡信息配置：jsonObject格式（含卡号、开户行等）
     */
    @JsonProperty("card_info")
    @NotNull(message = "结算卡信息不能为空")
    @Schema(description = "结算卡信息配置，jsonObject格式（开通中信E管家需配置elec_acct_config）",
            example = "{\"card_type\":\"1\",\"card_name\":\"张三\",\"card_no\":\"6222021234567890123\"}",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String cardInfo;

    /**
     * 结算卡正面：文件类型F13（个体必填，企业对私必填）
     */
    @JsonProperty("settle_card_front_pic")
    @NotBlank(message = "结算卡正面不能为空（企业对公可省略）")
//    @Size(max = 64, message = "结算卡正面图片标识长度不能超过64字符")
    @Schema(description = "结算卡正面，文件类型F13（个体必填，企业对私必填、对公可省略）",
            example = "57cc7f00-600a-33ab-b614-6221bbf2e530",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String settleCardFrontPic;

    /**
     * 结算规则配置：jsonObject格式
     */
    @JsonProperty("settle_config")
    @JsonDeserialize(using = EmptyStringToMapDeserializer.class)
    @Schema(description = "结算规则配置，jsonObject格式（如结算周期、方式）",
            example = "{\"cycle\":\"T1\",\"type\":\"AUTO\"}")
    private Map<String, Object> settleConfig;

    /**
     * 取现信息配置：jsonArray格式
     */
    @JsonProperty("cash_config")
    @JsonDeserialize(using = EmptyStringToListMapDeserializer.class)
    @Schema(description = "取现信息配置，jsonArray格式（如取现限额、频次）",
            example = "[{\"limit\":\"10000\",\"day\":\"1\"}]")
    private List<Map<String, Object>> cashConfig;

    /**
     * 空字符串转Map反序列化器
     */
    public static class EmptyStringToMapDeserializer extends com.fasterxml.jackson.databind.JsonDeserializer<Map<String, Object>> {
        @Override
        public Map<String, Object> deserialize(com.fasterxml.jackson.core.JsonParser jsonParser,
                                               com.fasterxml.jackson.databind.DeserializationContext deserializationContext)
                throws java.io.IOException {
            String text = jsonParser.getText();
            if (text == null || text.trim().isEmpty()) {
                return Collections.emptyMap();
            }
            return jsonParser.readValueAs(Map.class);
        }
    }

    /**
     * 空字符串转List<Map>反序列化器
     */
    public static class EmptyStringToListMapDeserializer extends com.fasterxml.jackson.databind.JsonDeserializer<List<Map<String, Object>>> {
        @Override
        public List<Map<String, Object>> deserialize(com.fasterxml.jackson.core.JsonParser jsonParser,
                                                    com.fasterxml.jackson.databind.DeserializationContext deserializationContext)
                throws java.io.IOException {
            String text = jsonParser.getText();
            if (text == null || text.trim().isEmpty()) {
                return Collections.emptyList();
            }
            return jsonParser.readValueAs(List.class);
        }
    }

    // ============================= 其他公共字段 =============================
    /**
     * 商户通知标识：M=短信，E=邮件，A=都通知，空=不通知
     */
    @JsonProperty("sms_send_flag")
    @Pattern(regexp = "^(M|E|A)$", message = "通知标识必须为M（短信）、E（邮件）或A（都通知）")
    @Schema(description = "商户通知标识：M=发送短信，E=发送邮件，A=都通知，空=不通知",
            example = "M")
    private String smsSendFlag;

    /**
     * 管理员账号：全局唯一，支持英文/数字/下划线（企业必填，个体非必填）
     */
    @JsonProperty("login_name")
    @Pattern(regexp = "^[a-zA-Z0-9_]{4,32}$", message = "管理员账号支持英文、数字、下划线，长度4-32位")
    @Schema(description = "管理员账号，用于商户平台登录（全局唯一，企业必填，个体非必填）",
            example = "huifu001")
    private String loginName;

    /**
     * 商户主页URL
     */
    @JsonProperty("mer_url")
    @Size(max = 256, message = "商户主页URL长度不能超过256字符")
    @Pattern(regexp = "^https?://.*$", message = "商户主页URL格式错误，需以http/https开头")
    @Schema(description = "商户主页URL",
            example = "https://paas.huifu.com/")
    private String merUrl;

    /**
     * 商户ICP备案编号：PC网站+特定业务场景时必填
     */
    @JsonProperty("mer_icp")
    @Size(max = 50, message = "ICP备案编号长度不能超过50字符")
    @Schema(description = "商户ICP备案编号/网站许可证号：PC网站+（企业开通快捷/网银/分账20%+等）或（个体开通分账10%+）时必填",
            example = "沪ICP备06046402号-28")
    private String merIcp;

    /**
     * 店铺门头照：文件类型F22（线下场景/微信支付宝实名认证时必填）
     */
    @JsonProperty("store_header_pic")
//    @Size(max = 64, message = "店铺门头照图片标识长度不能超过64字符")
    @Schema(description = "店铺门头照，文件类型F22（线下场景/微信支付宝实名认证时必填）",
            example = "57cc7f00-600a-33ab-b614-6221bbf2e530")
    private String storeHeaderPic;

    /**
     * 店铺内景照：文件类型F24（线下场景/微信支付宝实名认证时必填）
     */
    @JsonProperty("store_indoor_pic")
//    @Size(max = 64, message = "店铺内景照图片标识长度不能超过64字符")
    @Schema(description = "店铺内景/工作区域照，文件类型F24（线下场景/微信支付宝实名认证时必填）",
            example = "57cc7f00-600a-33ab-b614-6221bbf2e530")
    private String storeIndoorPic;

    /**
     * 店铺收银台照：文件类型F105（线下场景时必填）
     */
    @JsonProperty("store_cashier_desk_pic")
//    @Size(max = 64, message = "收银台照图片标识长度不能超过64字符")
    @Schema(description = "店铺收银台/公司前台照，文件类型F105（线下场景时必填）",
            example = "57cc7f00-600a-33ab-b614-6221bbf2e530")
    private String storeCashierDeskPic;

    /**
     * 外部商户号：关联外部系统商户号
     */
    @JsonProperty("ext_mer_id")
    @Size(max = 64, message = "外部商户号长度不能超过64字符")
    @Schema(description = "外部商户号，支持关联外部商户系统中的商户号",
            example = "HF100001")
    private String extMerId;

    /**
     * 备注内容
     */
    @JsonProperty("remarks")
    @Size(max = 300, message = "备注内容长度不能超过300字符")
    @Schema(description = "备注内容",
            example = "华东分公司")
    private String remarks;

    /**
     * 异步通知地址：审核结果推送地址
     */
    @JsonProperty("async_return_url")
    @Size(max = 120, message = "异步通知地址长度不能超过120字符")
    @Pattern(regexp = "^https?://.*$", message = "异步通知地址格式错误，需以http/https开头")
    @Schema(description = "审核结果消息接收地址，为空时不推送消息",
            example = "http://service.example.com/to/path")
    private String asyncReturnUrl;

    /**
     * 商户身份：0=下级商户，空=普通商户
     */
    @JsonProperty("head_office_flag")
    @Pattern(regexp = "^0$", message = "商户身份只能为0（下级商户）或空（普通商户）")
    @Schema(description = "商户身份：0=下级商户，不传默认普通商户（开通下级需先调用权限接口）",
            example = "0")
    private String headOfficeFlag;

    /**
     * 上级商户汇付ID：head_office_flag=0时必填
     */
    @JsonProperty("head_huifu_id")
    @Size(max = 18, message = "上级商户汇付ID长度不能超过18字符")
    @Schema(description = "上级商户汇付ID，head_office_flag=0时必填",
            example = "6666000123123123")
    private String headHuifuId;

    private String merchantType;

    private String applyNo;

    /**
     * 汇付商户ID（编辑模式必传）
     */
    @JsonProperty("huifu_id")
    @Schema(description = "汇付商户ID，编辑模式必传",
            example = "6666000188859151")
    private String huifuId;

    private List<String> region;

    /**
     * 微信支付宝MCC
     */
    @JsonProperty("wx_aipay_mcc")
    @Size(max = 32, message = "微信支付宝MCC长度不能超过32字符")
    @Schema(description = "微信支付宝MCC编码",
            example = "5311")
    private String wxAipayMcc;

    /**
     * 银联银行卡MCC
     */
    @JsonProperty("yl_mcc")
    @Size(max = 32, message = "银联银行卡MCC长度不能超过32字符")
    @Schema(description = "银联银行卡MCC编码",
            example = "5311")
    private String ylMcc;
}