package com.example.ht.membership.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

/**
 * 管理端-修改用户会员套餐请求
 * <p>语义：
 * <ul>
 *   <li>packageId = 0：取消会员（is_vip=0，package_id 清空）</li>
 *   <li>packageId &gt; 0：设置为新套餐；expireTime 不传时——用户当前有效则保留原到期时间，
 *       否则按「当前时间 + 套餐 validDays」重算</li>
 * </ul>
 *
 * @author BlackJack
 * @date 2026-10-23
 */
@Data
public class AdminUpdateUserPackageDTO {

    /** 目标套餐ID（0=取消会员） */
    @NotNull(message = "套餐ID不能为空")
    private Long packageId;

    /** 到期时间（可选；不传按上述语义自动处理） */
    private LocalDateTime expireTime;
}
