package com.example.ht.dto.merchant;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.util.List;
import java.util.Map;

/**
 * 企业商户进件请求实体类
 * 继承公共父类，补充企业特有字段，按企业参数规则调整校验
 */
@Data
@Schema(description = "企业商户进件请求参数")
public class EnterpriseMerchantRequest extends BaseMerchantRegistrationRequest {

    // ============================= 企业特有基础字段 =============================
    /**
     * 商户简称：最少4字符（企业必填，个体非必填）
     */
    @JsonProperty("short_name")
    @NotBlank(message = "企业商户简称不能为空")
    @Size(min = 4, max = 64, message = "商户简称最少4字符，最长64字符")
    @Schema(description = "商户简称，最少4字符（会展示在消费账单上，企业必填）",
            example = "汇付商城",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String shortName;

    /**
     * 小票名称：展示在POS小票上（企业必填）
     */
    @JsonProperty("receipt_name")
    @NotBlank(message = "小票名称不能为空")
    @Size(max = 50, message = "小票名称长度不能超过50字符")
    @Schema(description = "小票名称，展示在POS小票上",
            example = "汇付商城",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String receiptName;

    /**
     * 商户英文名称
     */
    @JsonProperty("mer_en_name")
    @Size(max = 256, message = "商户英文名称长度不能超过256字符")
    @Schema(description = "商户英文名称",
            example = "huifupay")
    private String merEnName;

    /**
     * 公司类型：当use_head_info_flag=Y时不填
     */
    @JsonProperty("ent_type")
    @NotBlank(message = "公司类型不能为空（use_head_info_flag=Y时可省略）")
    @Pattern(regexp = "^[12345679]$", message = "公司类型错误：1=政府机构，2=国营，3=私营，4=外资，5=个体工商户，6=其它，7=事业单位，9=业主委员会")
    @Size(max = 1, message = "公司类型长度只能为1字符")
    @Schema(description = "公司类型（use_head_info_flag=Y时可省略）",
            example = "1",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String entType;

    /**
     * 经营类型：1=实体，2=虚拟（当use_head_info_flag=Y时不填）
     */
    @JsonProperty("busi_type")
    @Pattern(regexp = "^[12]$", message = "经营类型必须为1（实体）或2（虚拟）")
    @Size(max = 1, message = "经营类型长度只能为1字符")
    @Schema(description = "经营类型：1=实体，2=虚拟（use_head_info_flag=Y时可省略）",
            example = "1")
    private String busiType;

    // ============================= 企业营业执照相关字段 =============================
    /**
     * 证照图片：文件类型F07（企业必填）
     */
    @JsonProperty("license_pic")
    @NotBlank(message = "营业执照图片不能为空（use_head_info_flag=Y时可省略）")
    @Schema(description = "营业执照图片，文件类型F07（use_head_info_flag=Y时可省略）",
            example = "57cc7f00-600a-33ab-b614-6221bbf2e530",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String licensePic;

    /**
     * 证照编号：营业执照编号（企业必填，use_head_info_flag=Y时不填）
     */
    @JsonProperty("license_code")
    @NotBlank(message = "营业执照编号不能为空（use_head_info_flag=Y时可省略）")
    @Size(max = 18, message = "营业执照编号长度不能超过18字符")
    @Schema(description = "营业执照编号（use_head_info_flag=Y时可省略；业主委员会填负责人身份证号）",
            example = "92650109MA79R8E308",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String licenseCode;

    /**
     * 证照类型：默认NATIONAL_LEGAL_MERGE
     */
    @JsonProperty("license_type")
    @Size(max = 32, message = "证照类型长度不能超过32字符")
    @Schema(description = "证照类型，默认NATIONAL_LEGAL_MERGE（参见机构证照类型说明）",
            example = "NATIONAL_LEGAL",
            defaultValue = "NATIONAL_LEGAL_MERGE")
    private String licenseType;

    /**
     * 证照有效期类型：0=非长期，1=长期（use_head_info_flag=Y时不填）
     */
    @JsonProperty("license_validity_type")
    @NotBlank(message = "营业执照有效期类型不能为空（use_head_info_flag=Y时可省略）")
    @Pattern(regexp = "^[01]$", message = "证照有效期类型必须为0（非长期）或1（长期）")
    @Size(max = 1, message = "证照有效期类型长度只能为1字符")
    @Schema(description = "营业执照有效期类型：0=非长期，1=长期（use_head_info_flag=Y时可省略）",
            example = "0",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String licenseValidityType;

    /**
     * 证照有效期开始日期：格式yyyyMMdd（use_head_info_flag=Y时不填）
     */
    @JsonProperty("license_begin_date")
    @NotBlank(message = "营业执照有效期开始日期不能为空（use_head_info_flag=Y时可省略）")
    @Pattern(regexp = "^\\d{8}$", message = "营业执照开始日期格式错误，应为yyyyMMdd")
    @Schema(description = "营业执照有效期开始日期，格式：yyyyMMdd（use_head_info_flag=Y时可省略）",
            example = "20220125",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String licenseBeginDate;

    /**
     * 证照有效期截止日期：格式yyyyMMdd（非长期时必填，use_head_info_flag=Y时不填）
     */
    @JsonProperty("license_end_date")
    @Size(max = 8, message = "营业执照截止日期长度不能超过8字符")
    @Pattern(regexp = "^\\d{8}$", message = "营业执照截止日期格式错误，应为yyyyMMdd")
    @Schema(description = "营业执照有效期截止日期，格式：yyyyMMdd（license_validity_type=0时必填，=1时可空；use_head_info_flag=Y时可省略）",
            example = "20320125")
    private String licenseEndDate;

    // ============================= 企业注册信息相关字段 =============================
    /**
     * 成立时间：格式yyyyMMdd（企业必填）
     */
    @JsonProperty("found_date")
    @NotBlank(message = "企业成立时间不能为空")
    @Pattern(regexp = "^\\d{8}$", message = "成立时间格式错误，应为yyyyMMdd")
    @Schema(description = "企业成立时间，格式：yyyyMMdd",
            example = "20091212",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String foundDate;

    /**
     * 注册资本：保留两位小数（国营/私营/外资等必填，政府机构可空）
     */
    @JsonProperty("reg_capital")
    @Pattern(regexp = "^\\d+(\\.\\d{1,2})?$", message = "注册资本格式错误，需保留两位小数（如100.00）")
    @Size(max = 16, message = "注册资本长度不能超过16字符")
    @Schema(description = "注册资本，保留两位小数（国营/私营/外资/事业单位/其他/集体经济必填，政府机构/个体工商户可空）",
            example = "100.00")
    private String regCapital;

    /**
     * 经营范围
     */
    @JsonProperty("business_scope")
    @Size(max = 1000, message = "经营范围长度不能超过1000字符")
    @Schema(description = "企业经营范围",
            example = "日用百货、化妆品、珠宝、化工原料及产品(除危险品)")
    private String businessScope;

    /**
     * 注册省：参考地区码（use_head_info_flag=Y时不填）
     */
    @JsonProperty("reg_prov_id")
    @Size(max = 6, message = "注册省编码长度不能超过6字符")
    @Schema(description = "企业注册省，参考地区码（use_head_info_flag=Y时可省略）",
            example = "310000")
    private String regProvId;

    /**
     * 注册市：参考地区码（use_head_info_flag=Y时不填）
     */
    @JsonProperty("reg_area_id")
    @Size(max = 6, message = "注册市编码长度不能超过6字符")
    @Schema(description = "企业注册市，参考地区码（use_head_info_flag=Y时可省略）",
            example = "310100")
    private String regAreaId;

    /**
     * 注册区：参考地区码（use_head_info_flag=Y时不填，必填）
     */
    @JsonProperty("reg_district_id")
    @NotBlank(message = "企业注册区不能为空（use_head_info_flag=Y时可省略）")
    @Size(max = 6, message = "注册区编码长度不能超过6字符")
    @Schema(description = "企业注册区，参考地区码（use_head_info_flag=Y时可省略）",
            example = "310101",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String regDistrictId;

    /**
     * 注册详细地址：营业执照住所（use_head_info_flag=Y时不填，必填）
     */
    @JsonProperty("reg_detail")
    @NotBlank(message = "企业注册详细地址不能为空（use_head_info_flag=Y时可省略）")
    @Size(max = 255, message = "注册详细地址长度不能超过255字符")
    @Schema(description = "企业注册详细地址（营业执照住所，use_head_info_flag=Y时可省略）",
            example = "上海市徐汇区XX路XX号",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String regDetail;

    // ============================= 企业法人/联系人扩展字段 =============================
    /**
     * 法人姓名：企业必填（use_head_info_flag=Y时不填）
     */
    @JsonProperty("legal_name")
    @NotBlank(message = "法人姓名不能为空（use_head_info_flag=Y时可省略）")
    @Size(max = 32, message = "法人姓名长度不能超过32字符（最大16个汉字）")
    @Schema(description = "法人姓名（use_head_info_flag=Y时可省略）",
            example = "张三",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String legalName;

    /**
     * 法人证件类型：参考自然人证件类型（use_head_info_flag=Y时不填，必填）
     */
    @JsonProperty("legal_cert_type")
    @NotBlank(message = "法人证件类型不能为空（use_head_info_flag=Y时可省略）")
    @Size(max = 2, message = "法人证件类型长度不能超过2字符")
    @Schema(description = "法人证件类型（参考自然人证件类型，use_head_info_flag=Y时可省略；全域资金只支持身份证）",
            example = "00",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String legalCertType;

    /**
     * 法人手机号：全域资金业务必填
     */
    @JsonProperty("legal_mobile_no")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "法人手机号格式错误，需为11位数字")
    @Size(max = 11, message = "法人手机号长度不能超过11字符")
    @Schema(description = "法人手机号（全域资金管理业务必填）",
            example = "13911111111")
    private String legalMobileNo;

    /**
     * 受益人列表：jsonArray格式
     */
    @JsonProperty("beneficiary_info")
    @Schema(description = "受益人列表，jsonArray格式",
            example = "[{\"name\":\"张三\",\"cert_no\":\"310112200001018888\"}]")
    private List<Map<String, Object>> beneficiaryInfo;

    /**
     * 联系人姓名：默认法人姓名
     */
    @JsonProperty("contact_name")
    @Size(max = 128, message = "联系人姓名长度不能超过128字符")
    @Schema(description = "联系人姓名，默认法人姓名",
            example = "张三")
    private String contactName;

    /**
     * 客服电话：默认联系人手机号
     */
    @JsonProperty("service_phone")
    @Size(max = 32, message = "客服电话长度不能超过32字符")
    @Schema(description = "客服电话，默认联系人手机号",
            example = "021XXXXXXXX")
    private String servicePhone;

    // ============================= 企业结算扩展字段 =============================
    /**
     * 开户许可证：文件类型F08（对公账户必填）
     */
    @JsonProperty("reg_acct_pic")
    // @Size(max = 64, message = "开户许可证图片标识长度不能超过64字符") // 前端传完整URL，后端会转换为file_id
    @Schema(description = "开户许可证，文件类型F08（企业对公账户必填，对私可省略）",
            example = "57cc7f00-600a-33ab-b614-6221bbf2e530")
    private String regAcctPic;

    /**
     * 基本存款账户编号/核准号：特定地区必填
     */
    @JsonProperty("open_licence_no")
    @Size(max = 32, message = "基本存款账户编号长度不能超过32字符")
    @Schema(description = "基本存款账户编号（或开户许可证核准号）：特定地区（如江苏、浙江等）必填；use_head_info_flag=Y时可省略",
            example = "J2900123456789")
    private String openLicenceNo;

    /**
     * 持卡人身份证国徽面：对私必填，文件类型F56
     */
    @JsonProperty("settle_cert_back_pic")
    // @Size(max = 64, message = "持卡人身份证国徽面标识长度不能超过64字符") // 前端传完整URL，后端会转换为file_id
    @Schema(description = "持卡人身份证国徽面，文件类型F56（对私结算必填，对公可省略）",
            example = "57cc7f00-600a-33ab-b614-6221bbf2e530")
    private String settleCertBackPic;

    /**
     * 持卡人身份证人像面：对私必填，文件类型F55
     */
    @JsonProperty("settle_cert_front_pic")
    // @Size(max = 64, message = "持卡人身份证人像面标识长度不能超过64字符") // 前端传完整URL，后端会转换为file_id
    @Schema(description = "持卡人身份证人像面，文件类型F55（对私结算必填，对公可省略）",
            example = "57cc7f00-600a-33ab-b614-6221bbf2e530")
    private String settleCertFrontPic;

    /**
     * 授权委托书：对私非法人/对公非同名必填，文件类型F15/F520
     */
    @JsonProperty("auth_entrust_pic")
    // @Size(max = 64, message = "授权委托书图片标识长度不能超过64字符") // 前端传完整URL，后端会转换为file_id
    @Schema(description = "授权委托书，文件类型F15（常规）/F520（中信E管家）（对私非法人/对公非同名结算必填）",
            example = "57cc7f00-600a-33ab-b614-6221bbf2e530")
    private String authEntrustPic;

    // ============================= 企业上下级商户扩展字段 =============================
    /**
     * 使用上级资料标识：Y=复用上级，N=不复用
     */
    @JsonProperty("use_head_info_flag")
    @Pattern(regexp = "^(Y|N)$", message = "使用上级资料标识必须为Y（是）或N（否）")
    @Size(max = 1, message = "使用上级资料标识长度只能为1字符")
    @Schema(description = "是否复用上级商户资料：Y=是，N=否（复用字段见参数说明）",
            example = "Y",
            defaultValue = "N")
    private String useHeadInfoFlag;

    // ============================= 重写父类字段（企业专属规则） =============================

    /**
     * 重写商户身份：企业支持1=总部，0=下级（父类只支持0）
     */
    @Override
    @JsonProperty("head_office_flag")
    @Pattern(regexp = "^[01]$", message = "商户身份必须为0（下级商户）或1（总部商户）")
    @Schema(description = "商户身份：1=总部商户，0=下级商户，不传默认普通商户（开通下级需先调用权限接口）",
            example = "0")
    public String getHeadOfficeFlag() {
        return super.getHeadOfficeFlag();
    }
}