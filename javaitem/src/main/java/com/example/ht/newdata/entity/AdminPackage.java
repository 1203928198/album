package com.example.ht.newdata.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 套餐信息表
 *
 * @author BlackJack
 * @date 2026-01-12
 * @update BlackJack 2026-01-12 增加 storageSize, durationType, sortOrder, deleted 字段
 * @update BlackJack 2026-01-15 增加 level 字段（套餐等级）
 */
@Data
@TableName("admin_package")
public class AdminPackage implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 状态：禁用 */
    public static final int STATUS_DISABLED = 0;
    /** 状态：启用 */
    public static final Integer STATUS_ENABLED = 1;

    /** 时长类型：半年 */
    public static final int DURATION_TYPE_HALF_YEAR = 1;
    /** 时长类型：年 */
    public static final int DURATION_TYPE_YEAR = 2;

    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 套餐名称 */
    @TableField("package_name")
    private String packageName;

    /** 套餐价格（精确到分） */
    @TableField("price")
    private BigDecimal price;

    /** 原价（用于显示划线价） */
    @TableField("original_price")
    private BigDecimal originalPrice;

    /** 有效期（天数，如30=30天） */
    @TableField("valid_days")
    private Integer validDays;

    /** 空间大小（300G/1T/无限） */
    @TableField("storage_size")
    private String storageSize;

    /** 空间类型  G或者T */
    @TableField("unit")
    private String unit;


    /** 时长类型：1-周(7天)，2-月(30天)，3-季(90天)，4-半年(180天)，5-年(365天)，6-2年(730天)，7-3年(1095天) */
    @TableField("duration_type")
    private Integer durationType;

    /** 特权信息（JSON字符串，如{"discount": "9折", "free_shipping": true}） */
    @TableField("privileges")
    private String privileges;

    /** 套餐描述 */
    @TableField("description")
    private String description;

    /** 排序 */
    @TableField("sort_order")
    private Integer sortOrder;

    /** 套餐等级，数字越大等级越高，不可重复 */
    @TableField("level")
    private Integer level;

    /** 状态（1=启用，0=禁用） */
    @TableField("status")
    private Integer status;


    /** 返佣比例（百分比，如10.00=10%） */
    @TableField("rebate_ratio")
    private BigDecimal rebateRatio;

    /** 预计返佣金额（根据价格和返佣比例计算） */
    @TableField("estimated_rebate")
    private BigDecimal estimatedRebate;

    /** 记录创建时间 */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 记录最后修改时间 */
    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 逻辑删除：0-未删除，1-已删除 */
    @TableLogic
    @TableField("deleted")
    private Integer deleted;

    /** 存储空间(字节)，0表示无限制 */
    @TableField("storage_bytes")
    private Long storageBytes;

    /** 套餐图标文件ID(sys_doc) */
    @TableField("icon_doc_id")
    private Long iconDocId;

    /**
     * 微信虚拟支付道具id,唯一
     */
    @TableField("mp_product_id")
    private String mpProductId;

}