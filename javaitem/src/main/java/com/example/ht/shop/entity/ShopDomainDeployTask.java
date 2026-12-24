package com.example.ht.shop.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("shop_domain_deploy_task")
public class ShopDomainDeployTask {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long shopId;
    private Long userId;
    private String action;
    private String domain;
    private String protocol;
    private Long certDocId;
    private Long privateKeyDocId;
    private String status;
    private String workerId;
    private String configVersion;
    private String errorMessage;
    private Integer retryCount;
    private LocalDateTime claimedTime;
    private LocalDateTime finishedTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
