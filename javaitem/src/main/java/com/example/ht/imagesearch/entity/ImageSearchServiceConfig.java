package com.example.ht.imagesearch.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("image_search_service_config")
public class ImageSearchServiceConfig {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("service_name")
    private String serviceName;

    @TableField("service_code")
    private String serviceCode;

    @TableField("base_url")
    private String baseUrl;

    @TableField("search_products_path")
    private String searchProductsPath;

    @TableField("enabled")
    private Boolean enabled;

    @TableField("is_default")
    private Boolean isDefault;

    @TableField("timeout_ms")
    private Integer timeoutMs;

    @TableField("remark")
    private String remark;

    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
