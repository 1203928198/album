package com.example.ht.user.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("pickup_point")
public class PickupPoint {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属店铺用户ID */
    private Long userId;

    private String name;

    /** 仓库名称 */
    private String warehouseName;

    private String phone;

    /** 联系人昵称（表字段 contact_nickname） */
    @TableField("contact_nickname")
    private String contactNickname;

    private String province;

    private String city;

    private String area;

    private String address;

    private String businessHours;

    /** 自提核销码（系统生成，不可手动改） */
    private String verifyCode;

    /** 补充说明 */
    private String remark;

    /** 提货点图片 */
    private String imageUrl;

    /** 纬度 */
    private java.math.BigDecimal latitude;

    /** 经度 */
    private java.math.BigDecimal longitude;

    private Integer isDefault;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}