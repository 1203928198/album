package com.example.ht.newdata.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 域名信息表实体类
 */
@Data
@TableName("admin_domain_info")
public class AdminDomainInfo {

    @TableId(type = IdType.AUTO)
    private Integer id; 
    
    private String domain; 
    
    private String type; 
    
    @TableField("ssl_status")
    private String sslStatus; 
    
    private String status; 
    
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime; 
    
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime modifyTime; 
}