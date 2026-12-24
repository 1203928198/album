package com.example.ht.onboard.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

@Data
@TableName("merchant_attachment")
public class MerchantAttachment {
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 申请单号
     */
    private String applyNo;
    
    /**
     * 文档类型
     */
    private String type;
    
    /**
     * 文件访问URI
     */
    private String uri;
    
    /**
     * 文件哈希值（用于防重复上传）
     */
    private String hash;
    
    /**
     * 原始文件名
     */
    private String originalFileName;
    
    /**
     * 文件大小（字节）
     */
    private Long fileSize;
    
    /**
     * 文件MIME类型
     */
    private String mimeType;
    
    /**
     * 文档描述/备注
     */
    private String description;
    
    /**
     * 文档状态：1-正常，0-已删除
     */
    private Integer status;
    
    /**
     * 审核状态：PENDING-待审核，APPROVED-通过，REJECTED-拒绝
     */
    private String reviewStatus;
    
    /**
     * 审核意见
     */
    private String reviewComment;
    
    /**
     * 审核人ID
     */
    private Long reviewerId;
    
    /**
     * 审核时间
     */
    private Date reviewTime;
    
    /**
     * 创建时间
     */
    private Date createTime;
    
    /**
     * 更新时间
     */
    private Date updateTime;
}

