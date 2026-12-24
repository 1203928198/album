package com.example.ht.dto;

import lombok.Data;

import java.util.List;

/**
 * 快递100查询响应DTO
 *
 * @author ht
 * @since 2024-01-01
 */
@Data
public class Kuaidi100QueryDTO {

    /**
     * 快递公司编码
     */
    private String com;

    /**
     * 快递单号
     */
    private String nu;

    /**
     * 状态码
     */
    private String status;

    /**
     * 消息
     */
    private String message;

    /**
     * 查询结果
     */
    private Boolean result;

    /**
     * 返回码
     */
    private String returnCode;

    /**
     * 物流轨迹列表
     */
    private List<LogisticsTrack> data;

    /**
     * 物流状态：0-在途，1-揽收，2-疑难，3-签收，4-退签，5-派件，6-退回，7-转投
     */
    private String state;

    @Data
    public static class LogisticsTrack {
        /**
         * 时间
         */
        private String time;

        /**
         * 格式化时间
         */
        private String ftime;

        /**
         * 物流轨迹描述
         */
        private String context;

        /**
         * 地区编码
         */
        private String areaCode;

        /**
         * 地区名称
         */
        private String areaName;

        /**
         * 状态
         */
        private String status;

        /**
         * 位置
         */
        private String location;
    }
}




