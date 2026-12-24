package com.example.ht.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 驾驶证识别结果
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class DrivingLicenseOcrResult {
    /** 身份证号 */
    private String idNumber;
    /** 姓名 */
    private String name;
    /** 性别 */
    private String gender;
    /** 国籍 */
    private String nationality;
    /** 住址 */
    private String address;
    /** 出生日期 */
    private String birthday;
    /** 初次领证日期 */
    private String issueDate;
    /** 准驾车型 */
    private String vehicleClass;
    /** 有效期起始 */
    private String validFrom;
    /** 有效期截止 */
    private String validTo;
    /** 印章文字 */
    private String officialSeal;
}
