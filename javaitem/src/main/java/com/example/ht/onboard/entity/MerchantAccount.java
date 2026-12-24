package com.example.ht.onboard.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

@Data
@TableName("merchant_account")
public class MerchantAccount {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String channel;
    private String merchantNo;
    private String ratePlan;
    private Integer status;
    private String configJson;
    private Date createTime;
    private Date updateTime;
}

