package com.example.ht.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 营业执照识别结果体
 * @author Truman
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class BusinessLicenseOcrResult {
    /** 单位名称 */
    private String companyName;

    /** 法人代表 */
    private String legalRepresentative;

    /** 企业类型 */
    private String type;

    /** 注册地址 */
    private String address;

    /** 统一社会信用代码 */
    private String socialCreditCode;

    /** 证件编号 */
    private String certificateNumber;

    /** 注册资本（万元） */
    private String registeredCapital;

    /** 实收资本（万元） */
    private String paidUpCapital;

    /** 成立日期（yyyy年MM月dd日格式） */
    private String establishmentDate;

    /** 有效期起始日期（yyyy年MM月dd日格式） */
    private String validityStartDate;

    /** 有效期截止日期（yyyy年MM月dd日格式） */
    private String validityEndDate;

    /** 核准日期（yyyy年MM月dd日格式） */
    private String approvalDate;

    /** 经营范围 */
    private String businessScope;

    /** 登记机关 */
    private String registrationAuthority;

    /** 税务登记号 */
    private String taxRegistrationNumber;

    /** 企业组成形式 */
    private String businessForm;
}
