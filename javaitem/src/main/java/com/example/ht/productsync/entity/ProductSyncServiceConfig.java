package com.example.ht.productsync.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 产品同步服务配置
 */
@Data
@TableName("product_sync_service")
public class ProductSyncServiceConfig {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 服务名称 */
    private String serviceName;

    /** 服务编码 */
    private String serviceCode;

    /** 服务地址 */
    private String baseUrl;

    /** 同步接口路径 */
    private String syncProductsPath;

    /** 请求超时（毫秒） */
    private Integer timeoutMs;

    /** 备注 */
    private String remark;

    /** 是否启用：0-否，1-是 */
    private Integer enabled;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
