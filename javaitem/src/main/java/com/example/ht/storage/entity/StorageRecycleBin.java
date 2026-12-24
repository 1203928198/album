package com.example.ht.storage.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("storage_recycle_bin")
public class StorageRecycleBin implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("user_id")
    private Long userId;

    @TableField("doc_id")
    private Long docId;

    @TableField("file_name")
    private String fileName;

    @TableField("size_bytes")
    private Long sizeBytes;

    @TableField("thumbnail")
    private String thumbnail;

    @TableField("product_ids")
    private String productIds;

    @TableField("expire_time")
    private LocalDateTime expireTime;

    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
