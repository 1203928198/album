package com.example.ht.dto.merchant;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 商户基本信息修改请求DTO
 * 用于调用汇付 POST /v2/merchant/basicdata/modify 接口
 *
 * @author Claude
 * @date 2026-01-31
 */
@Data
@Schema(description = "商户基本信息修改请求")
public class MerchantModifyRequest {

    // ============================= 必填字段 =============================

    @JsonProperty("req_seq_id")
    @Schema(description = "请求流水号（同一商户号当天唯一）", required = true, example = "MOD20260131120000001")
    private String reqSeqId;

    @JsonProperty("req_date")
    @Schema(description = "请求日期(yyyyMMdd)", required = true, example = "20260131")
    private String reqDate;

    @JsonProperty("upper_huifu_id")
    @Schema(description = "直属渠道号", required = true, example = "6666000021000120")
    private String upperHuifuId;

    @JsonProperty("huifu_id")
    @Schema(description = "商户汇付ID", required = true, example = "6666000107932702")
    private String huifuId;

    // ============================= 基本信息（商户未开通业务时可修改） =============================

    @JsonProperty("reg_name")
    @Schema(description = "商户名称（商户未开通业务时支持修改）", example = "上海汇付支付有限公司")
    private String regName;

    @JsonProperty("short_name")
    @Schema(description = "商户简称", example = "汇付商城")
    private String shortName;

    @JsonProperty("receipt_name")
    @Schema(description = "小票名称", example = "汇付商城")
    private String receiptName;

    @JsonProperty("mer_en_name")
    @Schema(description = "商户英文名称", example = "huifupay")
    private String merEnName;

    @JsonProperty("ent_type")
    @Schema(description = "公司类型（1-9）", example = "3")
    private String entType;

    @JsonProperty("mcc")
    @Schema(description = "所属行业MCC", example = "5311")
    private String mcc;

    // ============================= 营业执照信息 =============================

    @JsonProperty("license_type")
    @Schema(description = "营业执照类型", example = "NATIONAL_LEGAL")
    private String licenseType;

    @JsonProperty("license_code")
    @Schema(description = "营业执照编号（商户未开通业务时支持修改）", example = "92650109MA79R8E308")
    private String licenseCode;

    @JsonProperty("license_validity_type")
    @Schema(description = "营业执照有效期类型：0-非长期，1-长期", example = "0")
    private String licenseValidityType;

    @JsonProperty("license_begin_date")
    @Schema(description = "营业执照有效期开始日期(yyyyMMdd)", example = "20220125")
    private String licenseBeginDate;

    @JsonProperty("license_end_date")
    @Schema(description = "营业执照有效期截止日期(yyyyMMdd)", example = "20320125")
    private String licenseEndDate;

    @JsonProperty("license_pic")
    @Schema(description = "营业执照图片file_id", example = "57cc7f00-600a-33ab-b614-6221bbf2e529")
    private String licensePic;

    // ============================= 注册信息 =============================

    @JsonProperty("reg_prov_id")
    @Schema(description = "注册省编码", example = "310000")
    private String regProvId;

    @JsonProperty("reg_area_id")
    @Schema(description = "注册市编码", example = "310100")
    private String regAreaId;

    @JsonProperty("reg_district_id")
    @Schema(description = "注册区编码", example = "310101")
    private String regDistrictId;

    @JsonProperty("reg_detail")
    @Schema(description = "注册详细地址", example = "上海市徐汇区XX路XX号")
    private String regDetail;

    @JsonProperty("reg_capital")
    @Schema(description = "注册资本", example = "100.00")
    private String regCapital;

    @JsonProperty("business_scope")
    @Schema(description = "经营范围", example = "日用百货、化妆品")
    private String businessScope;

    @JsonProperty("found_date")
    @Schema(description = "成立时间(yyyyMMdd)", example = "20091212")
    private String foundDate;

    // ============================= 经营地址 =============================

    @JsonProperty("prov_id")
    @Schema(description = "经营省编码", example = "310000")
    private String provId;

    @JsonProperty("area_id")
    @Schema(description = "经营市编码", example = "310100")
    private String areaId;

    @JsonProperty("district_id")
    @Schema(description = "经营区编码", example = "310101")
    private String districtId;

    @JsonProperty("detail_addr")
    @Schema(description = "经营详细地址", example = "上海市徐汇区XX路XX号")
    private String detailAddr;

    // ============================= 法人信息 =============================

    @JsonProperty("legal_name")
    @Schema(description = "法人姓名", example = "张三")
    private String legalName;

    @JsonProperty("legal_cert_type")
    @Schema(description = "法人证件类型", example = "00")
    private String legalCertType;

    @JsonProperty("legal_cert_no")
    @Schema(description = "法人证件号码", example = "310112200001018888")
    private String legalCertNo;

    @JsonProperty("legal_cert_validity_type")
    @Schema(description = "法人证件有效期类型：0-非长期，1-长期", example = "0")
    private String legalCertValidityType;

    @JsonProperty("legal_cert_begin_date")
    @Schema(description = "法人证件有效期开始日期(yyyyMMdd)", example = "20200101")
    private String legalCertBeginDate;

    @JsonProperty("legal_cert_end_date")
    @Schema(description = "法人证件有效期截止日期(yyyyMMdd)", example = "20300101")
    private String legalCertEndDate;

    @JsonProperty("legal_addr")
    @Schema(description = "法人身份证地址", example = "上海市徐汇区XX路XX号")
    private String legalAddr;

    @JsonProperty("legal_mobile_no")
    @Schema(description = "法人手机号", example = "13917314256")
    private String legalMobileNo;

    @JsonProperty("legal_cert_front_pic")
    @Schema(description = "法人身份证人像面file_id", example = "57cc7f00-600a-33ab-b614-6221bbf2e529")
    private String legalCertFrontPic;

    @JsonProperty("legal_cert_back_pic")
    @Schema(description = "法人身份证国徽面file_id", example = "57cc7f00-600a-33ab-b614-6221bbf2e529")
    private String legalCertBackPic;

    // ============================= 联系人信息 =============================

    @JsonProperty("contact_name")
    @Schema(description = "联系人姓名", example = "张三")
    private String contactName;

    @JsonProperty("contact_email")
    @Schema(description = "联系人电子邮箱", example = "huifu@xxx.com")
    private String contactEmail;

    @JsonProperty("service_phone")
    @Schema(description = "客服电话", example = "021XXXXXXXX")
    private String servicePhone;

    @JsonProperty("contact_mobile_no")
    @Schema(description = "联系人手机号", example = "13800138000")
    private String contactMobileNo;

    // ============================= 结算卡信息 =============================

    @JsonProperty("card_info")
    @Schema(description = "结算卡信息(JSON字符串)")
    private String cardInfo;

    // ============================= 图片资料 =============================

    @JsonProperty("store_header_pic")
    @Schema(description = "门头照file_id", example = "57cc7f00-600a-33ab-b614-6221bbf2e529")
    private String storeHeaderPic;

    @JsonProperty("store_indoor_pic")
    @Schema(description = "内景照file_id", example = "57cc7f00-600a-33ab-b614-6221bbf2e529")
    private String storeIndoorPic;

    @JsonProperty("store_cashier_desk_pic")
    @Schema(description = "收银台照file_id", example = "57cc7f00-600a-33ab-b614-6221bbf2e529")
    private String storeCashierDeskPic;

    @JsonProperty("reg_acct_pic")
    @Schema(description = "开户许可证file_id", example = "57cc7f00-600a-33ab-b614-6221bbf2e529")
    private String regAcctPic;

    @JsonProperty("settle_cert_front_pic")
    @Schema(description = "结算人身份证人像面file_id", example = "57cc7f00-600a-33ab-b614-6221bbf2e529")
    private String settleCertFrontPic;

    @JsonProperty("settle_cert_back_pic")
    @Schema(description = "结算人身份证国徽面file_id", example = "57cc7f00-600a-33ab-b614-6221bbf2e529")
    private String settleCertBackPic;

    @JsonProperty("settle_card_front_pic")
    @Schema(description = "银行卡卡号面file_id", example = "57cc7f00-600a-33ab-b614-6221bbf2e529")
    private String settleCardFrontPic;

    @JsonProperty("auth_entrust_pic")
    @Schema(description = "授权委托书file_id", example = "57cc7f00-600a-33ab-b614-6221bbf2e529")
    private String authEntrustPic;

    // ============================= 协议与签约 =============================

    @JsonProperty("agreement_info")
    @Schema(description = "协议信息(JSON字符串)")
    private String agreementInfo;

    @JsonProperty("sign_user_info")
    @Schema(description = "签约人信息(JSON字符串)")
    private String signUserInfo;

    // ============================= 个人商户特有字段 =============================

    @JsonProperty("occupation")
    @Schema(description = "负责人职业(1A-1H)", example = "1D")
    private String occupation;

    // ============================= 异步通知 =============================

    @JsonProperty("async_return_url")
    @Schema(description = "异步通知地址", example = "http://xxx.com/callback")
    private String asyncReturnUrl;

    // ============================= 基本存款账户 =============================

    @JsonProperty("open_licence_no")
    @Schema(description = "基本存款账户编号或核准号", example = "J2900123456789")
    private String openLicenceNo;

    // ============================= 结算与取现配置 =============================

    @JsonProperty("settle_config")
    @Schema(description = "结算规则配置(JSON对象)", example = "{\"settle_cycle\":\"D1\"}")
    private Object settleConfig;

    @JsonProperty("cash_config")
    @Schema(description = "取现信息配置(JSON数组)", example = "[{\"cash_type\":\"D1\"}]")
    private Object cashConfig;
}
