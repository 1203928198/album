package com.example.ht.imagesearch.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 同步加速开通记录（管理端给商家开通/续期/取消）
 */
@Data
@TableName("sync_boost_grant")
public class SyncBoostGrant {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 商家用户ID */
    @TableField("user_id")
    private Long userId;

    /** 套餐ID */
    @TableField("package_id")
    private Long packageId;

    /** 开通时加速级别 1普通 2优先 3极速 */
    @TableField("level")
    private Integer level;

    /** 到期时间 */
    @TableField("expire_time")
    private LocalDateTime expireTime;

    /** 来源 admin=管理端开通 */
    @TableField("source")
    private String source;

    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
