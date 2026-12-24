package com.example.ht.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 行驶证识别结果
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class VehicleLicenseOcrResult {
    /** 车牌号码 */
    private String plateNumber;
    /** 车辆类型 */
    private String vehicleType;
    /** 所有人 */
    private String owner;
    /** 住址 */
    private String address;
    /** 使用性质 */
    private String useCharacter;
    /** 品牌型号 */
    private String model;
    /** 车辆识别代号 */
    private String vin;
    /** 发动机号码 */
    private String engineNumber;
    /** 注册日期 */
    private String registerDate;
    /** 发证日期 */
    private String issueDate;
    /** 车牌号码(副页) */
    private String plateNumberB;
    /** 号牌 */
    private String record;
    /** 核定载人数 */
    private String passengersNum;
    /** 总质量 */
    private String totalQuality;
    /** 整备质量 */
    private String prepareQuality;
    /** 外廓尺寸 */
    private String overallSize;
}
