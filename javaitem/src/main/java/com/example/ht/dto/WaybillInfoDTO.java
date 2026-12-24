package com.example.ht.dto;

import lombok.Data;

/**
 * 物流查询结果DTO
 * 用于接收微信 query_trace 接口返回的物流信息
 */
@Data
public class WaybillInfoDTO {

    /**
     * 物流状态
     * 0-运单不存在或未揽收
     * 1-已揽件
     * 2-运输中
     * 3-派件中
     * 4-已签收
     * 5-异常
     * 6-代签收
     */
    private Integer status;

    /**
     * 运单号
     */
    private String waybillId;

    /**
     * 运力公司编码
     */
    private String deliveryId;

    /**
     * 运力公司名称
     */
    private String deliveryName;

    /**
     * 获取状态描述文本
     */
    public String getStatusText() {
        if (status == null) {
            return "未知";
        }
        switch (status) {
            case 0: return "待揽收";
            case 1: return "已揽件";
            case 2: return "运输中";
            case 3: return "派件中";
            case 4: return "已签收";
            case 5: return "异常";
            case 6: return "代签收";
            default: return "未知";
        }
    }
}
