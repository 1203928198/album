package com.example.ht.membership.dto;


import com.example.ht.newdata.entity.AdminMemberAgentCard;
import com.example.ht.newdata.entity.AdminPackageCard;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.math.BigDecimal;
import java.util.List;

@Schema(name = "UserAgentDisDTO", description = "用户代理商的详情")
@Data
public class UserAgentDisDTO {

    /**
     * 用户姓名
     */
    @Schema(description = "用户姓名")
    private String name;

    /**
     * 总的卡密
     */
    @Schema(description = "总的卡密")
    private Long z_nums;

    /**
     * 已激活的卡密
     */
    @Schema(description = "已激活的卡密")
    private Long activate_nums;

    /**
     * 未激活的卡密
     */
    @Schema(description = "未激活的卡密")
    private Long InactiveNums;

    /**
     * 套餐列表
     */
    @Schema(description = "卡卷列表")
    private List<AdminMemberAgentCard> card_list;

    /**
     * 用户当前批发折扣率，1表示无折扣，0.5表示5折
     */
    @Schema(description = "用户当前批发折扣率，1表示无折扣，0.5表示5折")
    private BigDecimal discountRate;

}
