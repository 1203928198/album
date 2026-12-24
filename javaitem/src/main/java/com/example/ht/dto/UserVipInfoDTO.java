package com.example.ht.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Schema(description = "用户VIP信息")
public class UserVipInfoDTO {
    
    @Schema(description = "用户ID")
    private Long userId;
    
    @Schema(description = "是否VIP")
    private Boolean isVip;
    
    @Schema(description = "VIP等级")
    private String vipLevel;
    
    @Schema(description = "VIP到期时间")
    private LocalDateTime vipExpiration;
    
    @Schema(description = "会员套餐ID")
    private Long packageId;
    
    @Schema(description = "会员套餐名称")
    private String packageName;
    
    @Schema(description = "剩余天数")
    private Integer remainingDays;
    
    @Schema(description = "是否即将过期（7天内）")
    private Boolean isExpiringSoon;
}
