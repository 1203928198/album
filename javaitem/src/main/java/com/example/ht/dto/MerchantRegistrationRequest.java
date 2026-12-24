package com.example.ht.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.*;
import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 商户注册请求DTO
 * 用于接收前端提交的商户注册信息，包含企业和个体商户的共同字段
 * 并根据不同场景提供条件验证支持
 */
@Data
@Schema(description = "商户注册请求参数")
@AllArgsConstructor
@NoArgsConstructor
public class MerchantRegistrationRequest implements Serializable {

    // Java 8兼容：不使用@Serial注解（该注解是Java 14+特性）
    private static final long serialVersionUID = 1L;

    /**
     * 请求流水号
     * 同一商户号当天唯一，用于标识一次请求，防止重复提交
     */
    @JsonProperty("req_seq_id")
    @NotBlank(message = "请求流水号不能为空")
    @Schema(description = "请求流水号，同一商户号当天唯一", example = "REQ2023100100001", requiredMode = Schema.RequiredMode.REQUIRED)
    private String reqSeqId;

    /**
     * 请求日期
     * 格式：yyyyMMdd，如20231001
     */
    @JsonProperty("req_date")
    @NotBlank(message = "请求日期不能为空")
    @Pattern(regexp = "^\\d{8}$", message = "请求日期格式错误，应为yyyyMMdd")
    @Schema(description = "请求日期，格式：yyyyMMdd", example = "20231001", requiredMode = Schema.RequiredMode.REQUIRED)
    private String reqDate;

    /**
     * 直属渠道号
     * 从配置中获取的渠道商号
     */
    @JsonProperty("upper_huifu_id")
    @NotBlank(message = "直属渠道号不能为空")
    @Schema(description = "直属渠道号", example = "6666000169961295", requiredMode = Schema.RequiredMode.REQUIRED)
    private String upperHuifuId;

    /**
     * 商户名
     * 企业商户为营业执照上的名称，个人类商户为负责人姓名
     */
    @JsonProperty("reg_name")
    @NotBlank(message = "商户名不能为空")
    @Size(min = 2, max = 100, message = "商户名长度必须在2-100个字符之间")
    @Schema(description = "商户名，个人类商户为负责人姓名", example = "北京某某科技有限公司", requiredMode = Schema.RequiredMode.REQUIRED)
    private String regName;

    /**
     * 商户简称
     * 最少4个字符，用于显示和简称场景
     */
    @JsonProperty("short_name")
    @Size(min = 4, max = 50, message = "商户简称最少4个字符")
    @Schema(description = "商户简称，最少4个字符", example = "某某科技")
    private String shortName;

    /**
     * 所属行业
     * 参考汇付MCC编码标准
     */
    @JsonProperty("mcc")
    @NotBlank(message = "所属行业不能为空")
    @Pattern(regexp = "^\\d{4}$", message = "MCC编码必须为4位数字")
    @Schema(description = "所属行业，参考汇付MCC编码", example = "5411", requiredMode = Schema.RequiredMode.REQUIRED)
    private String mcc;

    /**
     * 场景类型
     * ONLINE：线上场景，OFFLINE：线下场景，ALL：线上线下
     */
    @JsonProperty("scene_type")
    @NotBlank(message = "场景类型不能为空")
    @Pattern(regexp = "^(ONLINE|OFFLINE|ALL)$", message = "场景类型必须为ONLINE、OFFLINE或ALL")
    @Schema(description = "场景类型，ONLINE：线上场景，OFFLINE：线下场景，ALL：线上线下",
            example = "ALL", requiredMode = Schema.RequiredMode.REQUIRED)
    private String sceneType;

    /**
     * 经营省
     * 参考地区码标准
     */
    @JsonProperty("prov_id")
    @Pattern(regexp = "^\\d{2}$", message = "省份编码必须为2位数字")
    @Schema(description = "经营省，参考地区码", example = "11")
    private String provId;

    /**
     * 经营市
     * 参考地区码标准
     */
    @JsonProperty("area_id")
    @Pattern(regexp = "^\\d{4}$", message = "城市编码必须为4位数字")
    @Schema(description = "经营市，参考地区码", example = "1101")
    private String areaId;

    /**
     * 经营区
     * 参考地区码标准
     */
    @JsonProperty("district_id")
    @NotBlank(message = "经营区不能为空")
    @Pattern(regexp = "^\\d{6}$", message = "地区编码必须为6位数字")
    @Schema(description = "经营区，参考地区码", example = "110101", requiredMode = Schema.RequiredMode.REQUIRED)
    private String districtId;

    /**
     * 经营详细地址
     * 当scene_type字段含有线下场景时必填
     */
    @JsonProperty("detail_addr")
    @Size(max = 200, message = "经营详细地址不能超过200个字符")
    @Schema(description = "经营详细地址，scene_type字段含有线下场景时必填",
            example = "北京市东城区某某街道100号")
    private String detailAddr;

    /**
     * 负责人证件号码
     * 只支持身份证号；年龄不允许小于18岁且不能大于80岁
     */
    @JsonProperty("legal_cert_no")
    @NotBlank(message = "负责人证件号码不能为空")
    @Pattern(regexp = "^[1-9]\\d{5}(18|19|20)\\d{2}((0[1-9])|(1[0-2]))(([0-2][1-9])|10|20|30|31)\\d{3}[0-9Xx]$",
            message = "身份证号码格式错误")
    @Schema(description = "负责人证件号码，只支持身份证号",
            example = "110101199001011234", requiredMode = Schema.RequiredMode.REQUIRED)
    private String legalCertNo;

    /**
     * 负责人证件有效期开始日期
     * 格式yyyyMMdd，开始日期需小于当前日期
     */
    @JsonProperty("legal_cert_begin_date")
    @NotBlank(message = "负责人证件有效期开始日期不能为空")
    @Pattern(regexp = "^\\d{8}$", message = "证件开始日期格式错误，应为yyyyMMdd")
    @Schema(description = "负责人证件有效期开始日期，格式yyyyMMdd",
            example = "20100101", requiredMode = Schema.RequiredMode.REQUIRED)
    private String legalCertBeginDate;

    /**
     * 负责人证件有效期类型
     * 1：长期有效；0：非长期有效
     */
    @JsonProperty("legal_cert_validity_type")
    @Pattern(regexp = "^[01]$", message = "证件有效期类型必须为0或1")
    @Schema(description = "负责人证件有效期类型，1：长期有效；0：非长期有效",
            example = "0", defaultValue = "0")
    private String legalCertValidityType;

    /**
     * 负责人证件有效期截止日期
     * 格式yyyyMMdd，结束日期大于当前日期
     */
    @JsonProperty("legal_cert_end_date")
    @NotBlank(message = "负责人证件有效期截止日期不能为空")
    @Pattern(regexp = "^\\d{8}$", message = "证件结束日期格式错误，应为yyyyMMdd")
    @Schema(description = "负责人证件有效期截止日期，格式yyyyMMdd",
            example = "20300101", requiredMode = Schema.RequiredMode.REQUIRED)
    private String legalCertEndDate;

    /**
     * 负责人身份证地址
     */
    @JsonProperty("legal_addr")
    @NotBlank(message = "负责人身份证地址不能为空")
    @Size(max = 200, message = "身份证地址不能超过200个字符")
    @Schema(description = "负责人身份证地址",
            example = "北京市东城区某某街道100号", requiredMode = Schema.RequiredMode.REQUIRED)
    private String legalAddr;

    /**
     * 负责人身份证国徽面
     * 涉及文件类型：F41，通常为图片的URL或Base64编码
     */
    @JsonProperty("legal_cert_back_pic")
    @NotBlank(message = "负责人身份证国徽面不能为空")
    @Schema(description = "负责人身份证国徽面，涉及文件类型：F41",
            example = "https://example.com/cert/back/123456.jpg", requiredMode = Schema.RequiredMode.REQUIRED)
    private String legalCertBackPic;

    /**
     * 负责人身份证人像面
     * 涉及文件类型：F40，通常为图片的URL或Base64编码
     */
    @JsonProperty("legal_cert_front_pic")
    @NotBlank(message = "负责人身份证人像面不能为空")
    @Schema(description = "负责人身份证人像面，涉及文件类型：F40",
            example = "https://example.com/cert/front/123456.jpg", requiredMode = Schema.RequiredMode.REQUIRED)
    private String legalCertFrontPic;

    /**
     * 负责人职业
     * 默认1D：商业工作人员
     */
    @JsonProperty("occupation")
    @Schema(description = "负责人职业，默认1D：商业工作人员",
            example = "1D", defaultValue = "1D")
    private String occupation;

    /**
     * 负责人手机号
     * 需为11位数字
     */
    @JsonProperty("contact_mobile_no")
    @NotBlank(message = "负责人手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式错误")
    @Schema(description = "负责人手机号，需为11位数字",
            example = "13800138000", requiredMode = Schema.RequiredMode.REQUIRED)
    private String contactMobileNo;

    /**
     * 负责人电子邮箱
     * 需要带@，遵循邮箱格式
     */
    @JsonProperty("contact_email")
    @NotBlank(message = "负责人电子邮箱不能为空")
    @Email(message = "电子邮箱格式错误")
    @Schema(description = "负责人电子邮箱，需要带@，遵循邮箱格式",
            example = "contact@example.com", requiredMode = Schema.RequiredMode.REQUIRED)
    private String contactEmail;

    /**
     * 结算卡信息配置
     * jsonObject格式，包含卡号、开户行等信息
     */
    @JsonProperty("card_info")
    @NotNull(message = "结算卡信息不能为空")
    @Schema(description = "结算卡信息配置，jsonObject格式",
            example = "{\"cardNo\":\"6222021234567890123\",\"bankName\":\"工商银行\"}",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private Map<String, Object> cardInfo;

    /**
     * 结算卡正面
     * 涉及文件类型：F13，通常为图片的URL或Base64编码
     */
    @JsonProperty("settle_card_front_pic")
    @NotBlank(message = "结算卡正面照片不能为空")
    @Schema(description = "结算卡正面，涉及文件类型：F13",
            example = "https://example.com/card/front/123456.jpg", requiredMode = Schema.RequiredMode.REQUIRED)
    private String settleCardFrontPic;

    /**
     * 结算规则配置
     * jsonObject格式，包含结算周期、结算方式等信息
     */
    @JsonProperty("settle_config")
    @Schema(description = "结算规则配置，jsonObject格式",
            example = "{\"cycle\":\"T1\",\"type\":\"AUTO\"}")
    private Map<String, Object> settleConfig;

    /**
     * 取现信息配置
     * jsonArray格式，包含多个取现规则配置
     */
    @JsonProperty("cash_config")
    @Schema(description = "取现信息配置，jsonArray格式",
            example = "[{\"limit\":\"10000\",\"day\":\"1\"}]")
    private List<Map<String, Object>> cashConfig;

    /**
     * 商户通知标识
     * M：发送短信通知；E：发送邮件通知；A：短信、邮件都通知；为空：不作通知
     */
    @JsonProperty("sms_send_flag")
    @Pattern(regexp = "^(M|E|A)$", message = "通知标识必须为M、E或A")
    @Schema(description = "商户通知标识，M：短信；E：邮件；A：都通知；为空：不通知",
            example = "A")
    private String smsSendFlag;

    /**
     * 管理员账号
     * 用于商户平台登录。全局唯一，支持英文、数字、下划线，区分大小写
     */
    @JsonProperty("login_name")
    @Pattern(regexp = "^[a-zA-Z0-9_]{4,20}$", message = "登录名只能包含英文、数字、下划线，长度4-20位")
    @Schema(description = "管理员账号，用于商户平台登录",
            example = "admin_123456")
    private String loginName;

    /**
     * 商户主页URL
     */
    @JsonProperty("mer_url")
    @Pattern(regexp = "^https?://.*$", message = "商户主页URL格式错误")
    @Schema(description = "商户主页URL",
            example = "https://www.example.com")
    private String merUrl;

    /**
     * 商户ICP备案编号或网站许可证号
     * 当有线上场景时必填
     */
    @JsonProperty("mer_icp")
    @Schema(description = "商户ICP备案编号或网站许可证号，有线上场景时必填",
            example = "京ICP备12345678号")
    private String merIcp;

    /**
     * 店铺门头照
     * 文件类型：F22，有线下场景时必填
     */
    @JsonProperty("store_header_pic")
    @Schema(description = "店铺门头照，文件类型：F22，有线下场景时必填",
            example = "https://example.com/store/header/123456.jpg")
    private String storeHeaderPic;

    /**
     * 店铺内景/工作区域照
     * 文件类型：F24，有线下场景时必填
     */
    @JsonProperty("store_indoor_pic")
    @Schema(description = "店铺内景/工作区域照，文件类型：F24，有线下场景时必填",
            example = "https://example.com/store/indoor/123456.jpg")
    private String storeIndoorPic;

    /**
     * 店铺收银台/公司前台照
     * 文件类型：F105，有线下场景时必填
     */
    @JsonProperty("store_cashier_desk_pic")
    @Schema(description = "店铺收银台/公司前台照，文件类型：F105，有线下场景时必填",
            example = "https://example.com/store/cashier/123456.jpg")
    private String storeCashierDeskPic;

    /**
     * 外部商户号
     * 支持关联外部商户系统中的商户号
     */
    @JsonProperty("ext_mer_id")
    @Schema(description = "外部商户号，关联外部商户系统中的商户号",
            example = "EXT123456789")
    private String extMerId;

    /**
     * 备注内容
     */
    @JsonProperty("remarks")
    @Size(max = 500, message = "备注内容不能超过500个字符")
    @Schema(description = "备注内容",
            example = "这是一个测试商户")
    private String remarks;

    /**
     * 异步通知地址
     * 审核结果消息接收地址，为空时不推送消息
     */
    @JsonProperty("async_return_url")
    @Pattern(regexp = "^https?://.*$", message = "异步通知地址格式错误")
    @Schema(description = "异步通知地址，审核结果消息接收地址",
            example = "https://www.example.com/callback")
    private String asyncReturnUrl;

    /**
     * 商户身份
     * 0：下级商户，不传默认普通商户
     */
    @JsonProperty("head_office_flag")
    @Pattern(regexp = "^0$", message = "商户身份只能为0")
    @Schema(description = "商户身份，0：下级商户，不传默认普通商户",
            example = "0")
    private String headOfficeFlag;

    /**
     * 上级商户汇付ID
     * 如果head_office_flag=0，则字段必填
     */
    @JsonProperty("head_huifu_id")
    @Schema(description = "上级商户汇付ID，如果head_office_flag=0，则字段必填",
            example = "6666000169961296")
    private String headHuifuId;

    /**
     * 斗拱e账户功能配置
     * 用于下级商户开通斗拱E账户功能
     */
    @JsonProperty("elec_acct_config")
    @Schema(description = "斗拱e账户功能配置，用于下级商户开通斗拱E账户功能",
            example = "{\"status\":\"OPEN\",\"limit\":\"50000\"}")
    private Map<String, Object> elecAcctConfig;

    @JsonProperty("merchantType")
    private String merchantType;
}
