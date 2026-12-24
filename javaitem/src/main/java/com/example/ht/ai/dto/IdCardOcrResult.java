package com.example.ht.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 身份证识别结果
 * @author Truman
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class IdCardOcrResult {
    /**
     * 姓名
     */
    private String name;

    /**
     * 性别
     */
    private String gender;

    /**
     * 民族
     */
    private String ethnicity;

    /**
     * 出生日期（格式：yyyyMMdd）
     */
    private String birthday;

    /**
     * 住址
     */
    private String address;

    /**
     * 公民身份证号码
     */
    private String idNumber;

    // 反面信息新增字段
    /**
     * 签发机关
     */
    private String issueAuthority;
    /**
     * 签发日期
     */
    private String issueDate;
    /**
     * 失效日期
     */
    private String expirationDate;
}
