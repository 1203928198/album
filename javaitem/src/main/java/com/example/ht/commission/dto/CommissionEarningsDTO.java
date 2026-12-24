package com.example.ht.commission.dto;

import com.example.ht.commission.enums.CommissionSourceType;
import com.example.ht.commission.enums.CommissionStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 佣金收入DTO
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Data
@Schema(description = "佣金收入信息")
public class CommissionEarningsDTO {

    @Schema(description = "记录ID")
    private Long id;

    @Schema(description = "佣金来源")
    private Integer sourceType;

    @Schema(description = "佣金来源描述")
    private String sourceTypeDesc;

    @Schema(description = "佣金类型")
    private Integer commissionType;

    @Schema(description = "佣金类型描述")
    private String commissionTypeDesc;

    @Schema(description = "佣金层级")
    private Integer commissionLevel;

    @Schema(description = "订单号")
    private String orderNo;

    @Schema(description = "基础金额")
    private BigDecimal baseAmount;

    @Schema(description = "佣金比例")
    private BigDecimal commissionRate;

    @Schema(description = "佣金金额")
    private BigDecimal commissionAmount;

    @Schema(description = "来源用户ID")
    private Long sourceUserId;

    @Schema(description = "来源用户昵称")
    private String sourceUserNickname;

    @Schema(description = "来源用户头像")
    private String sourceUserAvatar;

    @Schema(description = "状态：0-待结算，1-已结算，2-已提取")
    private Integer status;

    @Schema(description = "状态描述")
    private String statusDesc;

    @Schema(description = "结算时间")
    private LocalDateTime settleTime;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    /**
     * 设置来源类型描述（带来源用户昵称）
     */
    public void setSourceTypeDesc() {
        CommissionSourceType sourceTypeEnum = CommissionSourceType.getByCode(this.sourceType);
        String desc = sourceTypeEnum != null ? sourceTypeEnum.getDescription() : "佣金收入";
        if (this.sourceUserNickname != null && !this.sourceUserNickname.isEmpty()) {
            desc = desc + " - " + this.sourceUserNickname;
        }
        this.sourceTypeDesc = desc;
    }

    /**
     * 设置状态描述
     */
    public void setStatusDesc() {
        CommissionStatus statusEnum = CommissionStatus.getByCode(this.status);
        this.statusDesc = statusEnum != null ? statusEnum.getDescription() : "未知状态";
    }
}

