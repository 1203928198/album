package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 营销配置历史记录实体类
 */
@Data
@TableName("marketing_config_history")
public class MarketingConfigHistory {
    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("config_id")
    private Long configId;

    @TableField("config_type")
    private String configType;

    @TableField("config_content")
    private String configContent;

    @TableField("version")
    private Integer version;

    @TableField("remark")
    private String remark;

    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
