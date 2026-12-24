package com.example.ht.shop.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 店铺PDF文件表
 *
 * 业务通过 docId 关联 sys_doc，文件元数据（大小/MIME/存储key等）由 sys_doc 承载，不冗余
 */
@Data
@TableName("shop_pdf_file")
public class ShopPdfFile implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 店铺ID(shop_info.id) */
    @TableField("shop_id")
    private Long shopId;

    /** 上传用户ID(冗余shop_info.user_id,便于归属校验) */
    @TableField("user_id")
    private Long userId;

    /** PDF文件docId(sys_doc.id) */
    @TableField("doc_id")
    private Long docId;

    /** 展示文件名(为空时回退sys_doc.original_name) */
    @TableField("file_name")
    private String fileName;

    /** 排序值(越小越靠前) */
    @TableField("sort_order")
    private Integer sortOrder;

    /** 状态：1启用 0禁用 */
    @TableField("status")
    private Integer status;

    /** 逻辑删除：0未删 1已删 */
    @TableLogic
    @TableField("deleted")
    private Integer deleted;

    /** 创建时间 */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 文件访问地址(非数据库字段,由docId关联sys_doc解析) */
    @TableField(exist = false)
    private String fileUrl;
}
