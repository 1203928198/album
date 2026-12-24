package com.example.ht.user.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户相册实体类
 *
 * @author ht
 * @since 2024-12-02
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("user_album")
public class UserAlbum implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("user_id")
    private Long userId;

    @TableField("photo_url")
    private String photoUrl;

    /**
     * 照片类型：1=普通照片，2=封面照片
     */
    @TableField("photo_type")
    private Integer photoType;

    @TableField("sort_order")
    private Integer sortOrder;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;

    @TableLogic
    @TableField("deleted")
    private Integer deleted;
}
