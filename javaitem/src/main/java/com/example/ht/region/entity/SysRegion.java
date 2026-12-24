package com.example.ht.region.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 中国行政区划实体类
 * @author Truman
 */
@Data
@TableName("sys_region")
public class SysRegion {
    
    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 行政区划代码
     */
    private String code;
    
    /**
     * 名称
     */
    private String name;
    
    /**
     * 父级行政区划代码
     */
    private String parentCode;
    
    /**
     * 级别：1=省，2=市，3=区县
     */
    private Integer level;
}
