package com.example.ht.shop.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("shop_link_domain_config")
public class ShopLinkDomainConfig {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("domain_name")
    private String domainName;

    @TableField("base_url")
    private String baseUrl;

    @TableField("dns_record")
    private String dnsRecord;

    @TableField("audit_mode")
    private String auditMode;

    @TableField("verification_path")
    private String verificationPath;

    @TableField("enabled")
    private Boolean enabled;

    @TableField("is_default")
    private Boolean isDefault;

    @TableField("sort_order")
    private Integer sortOrder;

    @TableField("remark")
    private String remark;

    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
