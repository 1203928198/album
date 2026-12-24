package com.example.ht.doc.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("sys_doc")
public class SysDoc implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("owner_user_id")
    private Long ownerUserId;

    @TableField("source_type")
    private Integer sourceType;

    @TableField("storage_type")
    private Integer storageType;

    @TableField("local_key")
    private String localKey;

    @TableField("cos_key")
    private String cosKey;

    @TableField("oss_key")
    private String ossKey;

    @TableField("original_name")
    private String originalName;

    @TableField("mime_type")
    private String mimeType;

    @TableField("ext")
    private String ext;

    @TableField("size_bytes")
    private Long sizeBytes;

    @TableField("width")
    private Integer width;

    @TableField("height")
    private Integer height;

    @TableField("sha256")
    private String sha256;

    @TableField("phash")
    private Long phash;

    @TableField("status")
    private Integer status;

    @TableLogic
    @TableField("deleted")
    private Integer deleted;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;
}
