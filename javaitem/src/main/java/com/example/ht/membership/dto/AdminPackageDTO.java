package com.example.ht.membership.dto;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;

@Data
public class AdminPackageDTO {
    @TableId(type = IdType.AUTO)
    private Integer id;
    /** 套餐名称 */
    @TableField("package_name")
    private String packageName;

}
