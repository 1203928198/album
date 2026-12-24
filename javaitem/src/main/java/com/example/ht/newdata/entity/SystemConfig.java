package com.example.ht.newdata.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统配置表实体类
 */
@Data
@TableName("system_config")
public class SystemConfig {

    @TableId(type = IdType.AUTO)
    private Long id; 
    
    private Integer groupData;
    
    private String name; 
    
    @TableField("config_key")
    private String configKey; 
    
    @TableField("config_value")
    private String configValue; 
    
    @TableField("config_desc")
    private String configDesc; 
    
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime; 
    
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime; 
}