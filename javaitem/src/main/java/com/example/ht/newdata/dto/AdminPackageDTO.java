package com.example.ht.newdata.dto;

import com.example.ht.membership.dto.PackageBenefitDTO;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 套餐DTO（包含权益配置）
 * 用于套餐的创建、更新和查询响应
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class AdminPackageDTO {

    /**
     * 套餐ID
     */
    private Integer id;

    /**
     * 套餐名称
     */
    @NotBlank(message = "套餐名称不能为空")
    private String packageName;

    /**
     * 套餐价格
     */
    @NotNull(message = "套餐价格不能为空")
    private BigDecimal price;

    /**
     * 原价（用于显示划线价）
     */
    private BigDecimal originalPrice;

    /**
     * 有效期（天数）
     */
    @NotNull(message = "有效期不能为空")
    private Integer validDays;

    /**
     * 空间大小（300G/1T/无限）
     */
    private String storageSize;

    /**
     * 空间类型
     */
    private String unit;

    /**
     * 时长类型：1-周(7天)，2-月(30天)，3-季(90天)，4-半年(180天)，5-年(365天)，6-2年(730天)，7-3年(1095天)
     */
    private Integer durationType;

    /**
     * 特权信息（JSON字符串）
     */
    private String privileges;

    /**
     * 套餐描述
     */
    private String description;

    /**
     * 排序
     */
    private Integer sortOrder;

    /**
     * 状态：0-禁用，1-启用
     */
    private Integer status;

    /**
     * 套餐等级，数字越大等级越高，不可重复
     */
    private Integer level;

    /**
     * 返佣比例（百分比）
     */
    private BigDecimal rebateRatio;

    /**
     * 预计返佣金额
     */
    private BigDecimal estimatedRebate;

    /**
     * 微信虚拟支付道具ID（对应 admin_package.mp_product_id，唯一）。
     *
     * <p>由甲方在管理端「会员套餐」自己填写：先在微信虚拟支付后台「道具管理」建好道具，
     * 再把道具ID（字符串，如 yxc / scb / qyb）填到这里；小程序下单时作为
     * {@code requestVirtualPayment} 的 productId 传给微信。</p>
     *
     * <p>留空 = 未绑定（不预设、不自动生成）。允许清空：清空后库里存 NULL
     * （唯一索引允许多个 NULL，空串会互相冲突）。</p>
     */
    @Size(max = 20, message = "微信道具ID最长20个字符")
    @Pattern(regexp = "^$|^[A-Za-z0-9_]+$", message = "微信道具ID只能包含字母、数字、下划线")
    private String mpProductId;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 权益配置列表
     */
    private List<PackageBenefitDTO> benefits;

    /**
     * 套餐图标文件ID(sys_doc)
     */
    private Long iconDocId;

    /**
     * 套餐图标访问URL（仅返回用）
     */
    private String iconUrl;
}
