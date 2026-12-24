package com.example.ht.dto.merchant;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

/**
 * 个体商户进件请求实体类
 * 继承公共父类，补充个体特有字段，按个体参数规则调整校验
 */
@EqualsAndHashCode(callSuper = true)
@Data
@Schema(description = "个体商户进件请求参数")
public class IndividualMerchantRequest extends BaseMerchantRegistrationRequest {

    // ============================= 个体特有字段 =============================
    /**
     * 商户简称：最少4字符（个体非必填，企业必填）
     */
    @JsonProperty("short_name")
//    @Size(min = 4, max = 32, message = "商户简称最少4字符，最长32字符")
    @Schema(description = "商户简称，最少4字符（会展示在消费账单上）",
            example = "张三")
    private String shortName;

    /**
     * 负责人职业：默认1D（商业工作人员）
     */
    @JsonProperty("occupation")
    @Pattern(regexp = "^1[A-H]$", message = "职业编码错误，需为1A-1H（如1D=商业工作人员）")
    @Size(max = 2, message = "职业编码长度不能超过2字符")
    @Schema(description = "负责人职业，默认1D（商业工作人员）",
            example = "1G",
            defaultValue = "1D")
    private String occupation;

    // ============================= 重写父类字段（个体专属规则） =============================
    /**
     * 重写商户名：个体最大32字符（父类默认64字符）
     */
    @Override
    @JsonProperty("reg_name")
    @Size(max = 32, message = "个体商户名（负责人姓名）长度不能超过32字符")
    @Schema(description = "个体商户名，即负责人姓名",
            example = "张三",
            requiredMode = Schema.RequiredMode.REQUIRED)
    public String getRegName() {
        return super.getRegName();
    }

    /**
     * 重写管理员账号：个体非必填（企业必填）
     */
    @Override
    @JsonProperty("login_name")
    @Schema(description = "管理员账号，用于商户平台登录（个体非必填，企业必填）",
            example = "huifu001")
    public String getLoginName() {
        return super.getLoginName();
    }
}