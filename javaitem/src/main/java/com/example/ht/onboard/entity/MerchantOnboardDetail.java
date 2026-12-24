package com.example.ht.onboard.entity;

import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.ht.dto.merchant.BaseMerchantRegistrationRequest;
import lombok.Data;

import java.util.Date;

@Data
@TableName("merchant_onboard_detail")
public class MerchantOnboardDetail {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String applyNo;
    private Integer version;
    private String payloadJson;
    private String resultJson;
    /**
     * 汇付查询商户详情API返回的完整JSON
     */
    private String queryResultJson;
    /**
     * 查询时间
     */
    private Date queryTime;
    private Date createTime;

    @TableField(exist = false)
    private JSONObject payload;
    @TableField(exist = false)
    private JSONObject result;
}

