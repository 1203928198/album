package com.example.ht.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Schema(description = "当前会员信息")
public class CurrentMembershipDTO {
    
    @Schema(description = "会员ID")
    private Long membershipId;
    
    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "是否VIP")
    private Boolean isVip;

    @Schema(description = "会员卡号")
    private String cardNo;

    @Schema(description = "套餐ID")
    private Long packageId;
    
    @Schema(description = "套餐名称")
    private String packageName;
    
    @Schema(description = "会员等级")
    private Integer level;
    
    @Schema(description = "会员等级名称")
    private String levelName;
    
    @Schema(description = "开通时间")
    private LocalDateTime startTime;
    
    @Schema(description = "到期时间")
    private LocalDateTime expireTime;
    
    @Schema(description = "是否有效")
    private Boolean isValid;
    
    @Schema(description = "剩余天数")
    private Integer remainingDays;
    
    @Schema(description = "套餐价格")
    private BigDecimal price;
    
    @Schema(description = "套餐描述")
    private String description;
}
