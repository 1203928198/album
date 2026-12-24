package com.example.ht.newdata.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 *
 */
@Data
public class AdminPackageCardData implements Serializable {
    private List<PackageData> packages;           // 对应前端的 packages 数组
    private List<AdminPackageCard> adminPackageCardList;   // 套餐卡密关联列表
    private List<AdminMemberAgentCard> adminMemberAgentCardList; // 代理卡密列表


}