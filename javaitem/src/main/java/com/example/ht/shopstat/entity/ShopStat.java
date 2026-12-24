package com.example.ht.shopstat.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("shop_stat")
public class ShopStat {

    @TableId(value = "shop_id", type = IdType.INPUT)
    private Long shopId;
    private Long productTotal;
    private Long newProductNum;
    private Long popularity;
    private Long popularityBase;
    private Long dynamicNum;
    private LocalDate statDate;
    private Long version;
    private LocalDateTime syncTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
