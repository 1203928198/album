package com.example.ht.onboard.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

@Data
@TableName("merchant_onboard_log")
public class MerchantOnboardLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String applyNo;
    private String huifuId;
    private Long userId;
    private String logType;
    private String apiName;
    private String requestData;
    private String responseData;
    private Boolean success;
    private String respCode;
    private String respDesc;
    private Integer costMs;
    private Date createTime;
}
