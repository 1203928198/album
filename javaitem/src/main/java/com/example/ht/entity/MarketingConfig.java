package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 营销配置实体类
 */
@Data
@TableName("marketing_config")
public class MarketingConfig {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 配置类型: CLIENT_DOWNLOAD, WECHAT_FOLLOW
     */
    @TableField("config_type")
    private String configType;

    /**
     * JSON格式的配置内容
     */
    @TableField("config_content")
    private String configContent;

    /**
     * 是否启用: 0.禁用 1.启用
     */
    @TableField("is_enabled")
    private Integer isEnabled;

    /**
     * 版本号
     */
    @TableField("version")
    private Integer version;

    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
