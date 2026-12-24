package com.example.ht.membership.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 代理商套餐DTO
 */
@Data
public class AgentPlanDTO {
    /** 套餐ID */
    private Long id;
    
    /** 套餐名称 */
    private String packageName;
    
    /** 套餐描述 */
    private String description;
    
    /** 套餐价格 */
    private BigDecimal packagePrice;
    
    /** 包含卡密总数 */
    private Integer cardCount;
    
    /** 套餐状态 */
    private Integer status;

    /** 套餐等级（用于排序和展示） */
    private Integer level;

    /** 包含的会员套餐ID列表 */
    private List<Long> membershipIds;
    
    /** 会员套餐及其卡密数量映射 key:memberId, value:cardCount */
    private Map<String, Integer> membershipCards;
    
    /** 会员套餐详情列表 */
    private List<MembershipPlanDTO> membershipDetails;
    
    /** 是否推荐 */
    private Boolean recommend;
}
